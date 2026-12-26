package br.com.rpx.pactumapi.adapter.in.web;

import br.com.rpx.pactumapi.DespesasDeTeste;
import br.com.rpx.pactumapi.config.security.UsuarioAutenticadoResolver;
import br.com.rpx.pactumapi.domain.exception.DespesaNaoEncontradaException;
import br.com.rpx.pactumapi.domain.exception.LancamentoDuplicadoException;
import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import br.com.rpx.pactumapi.domain.port.in.AtualizarStatusDespesaUseCase;
import br.com.rpx.pactumapi.domain.port.in.CadastrarDespesaUseCase;
import br.com.rpx.pactumapi.domain.port.in.ConsultarVencimentoPadraoUseCase;
import br.com.rpx.pactumapi.domain.exception.ContaRecorrenteNaoEncontradaException;
import br.com.rpx.pactumapi.domain.exception.RegraDeNegocioException;
import br.com.rpx.pactumapi.domain.port.in.EditarDespesaUseCase;
import br.com.rpx.pactumapi.domain.port.in.ListarDespesasUseCase;
import br.com.rpx.pactumapi.domain.port.in.RemoverDespesaUseCase;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(value = DespesaController.class, excludeAutoConfiguration = SecurityAutoConfiguration.class)
class DespesaControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockitoBean CadastrarDespesaUseCase cadastrarUseCase;
    @MockitoBean ListarDespesasUseCase listarUseCase;
    @MockitoBean AtualizarStatusDespesaUseCase atualizarStatusUseCase;
    @MockitoBean EditarDespesaUseCase editarUseCase;
    @MockitoBean RemoverDespesaUseCase removerUseCase;
    @MockitoBean UsuarioAutenticadoResolver usuarioAutenticadoResolver;
    @MockitoBean ConsultarVencimentoPadraoUseCase vencimentoPadraoUseCase;

    /** 09/01/2027 ao meio-dia em São Paulo. */
    @TestConfiguration
    static class RelogioFixo {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2027-01-09T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        }
    }

    private static final UUID ID = UUID.randomUUID();
    private static final UUID USUARIO_ID = UUID.randomUUID();
    private static final Despesa DESPESA = DespesasDeTeste.despesa(ID, "Financiamento", new BigDecimal("1335.50"),
            StatusDespesa.PAGA, YearMonth.of(2025, 7), CategoriaDespesa.FINANCIAMENTO, USUARIO_ID, null);

    private static final String PAYLOAD_VALIDO = """
            {
              "descricao": "Financiamento do Carro",
              "valor": 1335.50,
              "status": "PAGA",
              "competencia": "2025-07",
              "categoria": "FINANCIAMENTO"
            }
            """;

    @Test
    void deve_retornar409_com_explicacao_ao_editar_para_competencia_ocupada() throws Exception {
        when(editarUseCase.editar(any(), any(), any())).thenThrow(new LancamentoDuplicadoException());

        mockMvc.perform(put("/api/v1/despesas/{id}", ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Já existe um lançamento desta conta recorrente nesse mês"));
    }

    @BeforeEach
    void setup() {
        when(usuarioAutenticadoResolver.getUsuarioId()).thenReturn(USUARIO_ID);
    }

    @Test
    void deve_retornar201_ao_cadastrar_despesa() throws Exception {
        when(cadastrarUseCase.cadastrar(any(), any())).thenReturn(DESPESA);

        mockMvc.perform(post("/api/v1/despesas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.descricao").value("Financiamento"));
    }

    @Test
    void deve_retornar422_ao_cadastrar_com_payload_invalido() throws Exception {
        mockMvc.perform(post("/api/v1/despesas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"descricao\":\"\",\"valor\":-1}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void deve_retornar200_ao_listar_despesas() throws Exception {
        when(listarUseCase.listar(any(), any(), any(), any())).thenReturn(List.of(DESPESA));

        mockMvc.perform(get("/api/v1/despesas").param("competencia", "2025-07"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.despesas[0].id").value(ID.toString()))
                .andExpect(jsonPath("$.total").value(1335.50));
    }

    @Test
    void deve_retornar200_ao_atualizar_status() throws Exception {
        when(atualizarStatusUseCase.atualizar(eq(ID), any(), any())).thenReturn(DESPESA);

        mockMvc.perform(patch("/api/v1/despesas/{id}/status", ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PAGA\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAGA"));
    }

    @Test
    void deve_retornar404_ao_atualizar_status_de_despesa_inexistente() throws Exception {
        when(atualizarStatusUseCase.atualizar(eq(ID), any(), any()))
                .thenThrow(new DespesaNaoEncontradaException(ID));

        mockMvc.perform(patch("/api/v1/despesas/{id}/status", ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PAGA\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void deve_retornar200_ao_editar_despesa() throws Exception {
        when(editarUseCase.editar(eq(ID), any(), any())).thenReturn(DESPESA);

        mockMvc.perform(put("/api/v1/despesas/{id}", ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()));
    }

    @Test
    void deve_retornar204_ao_remover_despesa() throws Exception {
        mockMvc.perform(delete("/api/v1/despesas/{id}", ID))
                .andExpect(status().isNoContent());
    }

    @Test
    void deve_retornar404_ao_remover_despesa_inexistente() throws Exception {
        doThrow(new DespesaNaoEncontradaException(ID)).when(removerUseCase).remover(eq(ID), any());

        mockMvc.perform(delete("/api/v1/despesas/{id}", ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    private static String payloadCom(String dataVencimento) {
        return PAYLOAD_VALIDO.replaceFirst("\\{", "{\"dataVencimento\": " + dataVencimento + ",");
    }

    private static Despesa pendenteComVencimento(LocalDate vencimento, StatusDespesa status) {
        return new Despesa(ID, "Aluguel", new BigDecimal("1200.00"), status, YearMonth.of(2027, 1),
                CategoriaDespesa.OUTROS, USUARIO_ID, null, vencimento, false);
    }

    @Test
    void deve_expor_vencimento_vencida_e_origem_quando_lista() throws Exception {
        when(listarUseCase.listar(any(), any(), any(), any())).thenReturn(List.of(
                pendenteComVencimento(LocalDate.of(2027, 1, 8), StatusDespesa.PENDENTE),
                pendenteComVencimento(LocalDate.of(2027, 1, 9), StatusDespesa.PENDENTE),
                pendenteComVencimento(LocalDate.of(2027, 1, 8), StatusDespesa.AGENDADA),
                pendenteComVencimento(LocalDate.of(2027, 1, 8), StatusDespesa.PAGA)));

        mockMvc.perform(get("/api/v1/despesas").param("competencia", "2027-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.despesas[0].dataVencimento").value("2027-01-08"))
                .andExpect(jsonPath("$.despesas[0].vencimentoAutomatico").value(false))
                .andExpect(jsonPath("$.despesas[0].vencida").value(true))
                .andExpect(jsonPath("$.despesas[1].vencida").value(false))
                .andExpect(jsonPath("$.despesas[2].vencida").value(false))
                .andExpect(jsonPath("$.despesas[3].vencida").value(false));
    }

    @Test
    void deve_repassar_a_data_como_escolhida_quando_informada() throws Exception {
        when(cadastrarUseCase.cadastrar(any(), any())).thenReturn(DESPESA);
        ArgumentCaptor<Despesa> entrada = ArgumentCaptor.forClass(Despesa.class);

        mockMvc.perform(post("/api/v1/despesas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadCom("\"2025-07-20\"")))
                .andExpect(status().isCreated());

        verify(cadastrarUseCase).cadastrar(entrada.capture(), any());
        assertThat(entrada.getValue().dataVencimento()).isEqualTo(LocalDate.of(2025, 7, 20));
        assertThat(entrada.getValue().vencimentoAutomatico()).isFalse();
    }

    @Test
    void deve_tratar_data_nula_como_omitida_quando_edita() throws Exception {
        when(editarUseCase.editar(eq(ID), any(), any())).thenReturn(DESPESA);
        ArgumentCaptor<Despesa> entrada = ArgumentCaptor.forClass(Despesa.class);

        mockMvc.perform(put("/api/v1/despesas/{id}", ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadCom("null")))
                .andExpect(status().isOk());

        verify(editarUseCase).editar(eq(ID), entrada.capture(), any());
        assertThat(entrada.getValue().dataVencimento()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"2027-02-30\"", "\"20/01/2027\"", "\"\"", "20000", "\"2027-01-08T10:00:00\""})
    void deve_retornar400_quando_a_data_e_mal_formada_ou_inexistente(String data) throws Exception {
        mockMvc.perform(post("/api/v1/despesas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadCom(data)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Requisição inválida"));
        verifyNoInteractions(cadastrarUseCase);
    }

    @Test
    void deve_retornar422_quando_a_data_esta_fora_do_intervalo() throws Exception {
        String mensagem = "O vencimento deve estar entre 01/01/2000 e 31/12/2100";
        when(cadastrarUseCase.cadastrar(any(), any())).thenThrow(new RegraDeNegocioException(mensagem));

        mockMvc.perform(post("/api/v1/despesas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadCom("\"2101-01-01\"")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(mensagem));
    }

    @Test
    void deve_retornar_o_vencimento_padrao() throws Exception {
        UUID conta = UUID.randomUUID();
        when(vencimentoPadraoUseCase.consultarVencimentoPadrao(YearMonth.of(2027, 1), conta, USUARIO_ID))
                .thenReturn(LocalDate.of(2027, 1, 10));

        mockMvc.perform(get("/api/v1/despesas/vencimento-padrao")
                        .param("competencia", "2027-01")
                        .param("contaRecorrenteId", conta.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.competencia").value("2027-01"))
                .andExpect(jsonPath("$.dataVencimento").value("2027-01-10"));
    }

    @Test
    void deve_retornar400_quando_o_padrao_e_consultado_sem_competencia() throws Exception {
        mockMvc.perform(get("/api/v1/despesas/vencimento-padrao"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parâmetro obrigatório ausente: competencia"));
    }

    @Test
    void deve_retornar400_quando_a_competencia_do_padrao_e_invalida() throws Exception {
        mockMvc.perform(get("/api/v1/despesas/vencimento-padrao").param("competencia", "2027-13"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parâmetro inválido: competencia"));
    }

    @Test
    void deve_retornar404_quando_a_conta_do_padrao_nao_e_do_usuario() throws Exception {
        UUID conta = UUID.randomUUID();
        when(vencimentoPadraoUseCase.consultarVencimentoPadrao(any(), eq(conta), any()))
                .thenThrow(new ContaRecorrenteNaoEncontradaException(conta));

        mockMvc.perform(get("/api/v1/despesas/vencimento-padrao")
                        .param("competencia", "2027-01")
                        .param("contaRecorrenteId", conta.toString()))
                .andExpect(status().isNotFound());
    }
}
