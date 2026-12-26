package br.com.rpx.pactumapi.adapter.in.web;

import br.com.rpx.pactumapi.DespesasDeTeste;
import br.com.rpx.pactumapi.config.security.UsuarioAutenticadoResolver;
import br.com.rpx.pactumapi.domain.exception.ContaRecorrenteNaoEncontradaException;
import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.ContaRecorrente;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.FrequenciaCobranca;
import br.com.rpx.pactumapi.domain.model.HistoricoValorContaRecorrente;
import br.com.rpx.pactumapi.domain.model.ProximaCobranca;
import br.com.rpx.pactumapi.domain.model.ProximasCobrancas;
import br.com.rpx.pactumapi.domain.model.ResumoContasRecorrentes;
import br.com.rpx.pactumapi.domain.model.StatusContaRecorrente;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import br.com.rpx.pactumapi.domain.model.TotalPorFormaPagamento;
import br.com.rpx.pactumapi.domain.port.in.AtualizarStatusContaRecorrenteUseCase;
import br.com.rpx.pactumapi.domain.port.in.CadastrarContaRecorrenteUseCase;
import br.com.rpx.pactumapi.domain.port.in.ConsultarHistoricoValorUseCase;
import br.com.rpx.pactumapi.domain.port.in.ConsultarProximasCobrancasUseCase;
import br.com.rpx.pactumapi.domain.port.in.ConsultarResumoContasRecorrentesUseCase;
import br.com.rpx.pactumapi.domain.port.in.EditarContaRecorrenteUseCase;
import br.com.rpx.pactumapi.domain.port.in.GerarLancamentosRecorrentesUseCase;
import br.com.rpx.pactumapi.domain.port.in.GerarLoteLancamentosRecorrentesUseCase;
import br.com.rpx.pactumapi.domain.port.in.ListarContasRecorrentesUseCase;
import br.com.rpx.pactumapi.domain.port.in.RemoverContaRecorrenteUseCase;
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
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(value = ContaRecorrenteController.class, excludeAutoConfiguration = SecurityAutoConfiguration.class)
class ContaRecorrenteControllerTest {

    // 02:00 UTC de 11/04 ainda é 10/04 em São Paulo
    @TestConfiguration
    static class RelogioFixo {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-04-11T02:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        }
    }

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockitoBean CadastrarContaRecorrenteUseCase cadastrarUseCase;
    @MockitoBean ListarContasRecorrentesUseCase listarUseCase;
    @MockitoBean EditarContaRecorrenteUseCase editarUseCase;
    @MockitoBean AtualizarStatusContaRecorrenteUseCase atualizarStatusUseCase;
    @MockitoBean RemoverContaRecorrenteUseCase removerUseCase;
    @MockitoBean GerarLancamentosRecorrentesUseCase gerarLancamentosUseCase;
    @MockitoBean GerarLoteLancamentosRecorrentesUseCase gerarLoteLancamentosUseCase;
    @MockitoBean ConsultarHistoricoValorUseCase consultarHistoricoValorUseCase;
    @MockitoBean ConsultarResumoContasRecorrentesUseCase consultarResumoUseCase;
    @MockitoBean ConsultarProximasCobrancasUseCase consultarProximasCobrancasUseCase;
    @MockitoBean UsuarioAutenticadoResolver usuarioAutenticadoResolver;

    private static final UUID ID = UUID.randomUUID();
    private static final UUID USUARIO_ID = UUID.randomUUID();
    private static final ContaRecorrente CONTA = new ContaRecorrente(ID, "Financiamento do Carro", new BigDecimal("1335.50"),
            CategoriaDespesa.FINANCIAMENTO, 10, YearMonth.of(2026, 1), null, StatusContaRecorrente.ATIVA, USUARIO_ID,
            FrequenciaCobranca.MENSAL, null, LocalDate.of(2026, 1, 10));

    private static final String PAYLOAD_VALIDO = """
            {
              "descricao": "Financiamento do Carro",
              "valorPadrao": 1335.50,
              "categoria": "FINANCIAMENTO",
              "diaVencimento": 10,
              "competenciaInicio": "2026-01",
              "frequencia": "MENSAL",
              "dataBaseCobranca": "2026-01-10"
            }
            """;

    @BeforeEach
    void setup() {
        when(usuarioAutenticadoResolver.getUsuarioId()).thenReturn(USUARIO_ID);
    }

    @Test
    void deve_retornar201_ao_cadastrar_conta_recorrente() throws Exception {
        when(cadastrarUseCase.cadastrar(any(), any())).thenReturn(CONTA);

        mockMvc.perform(post("/api/v1/contas-recorrentes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.status").value("ATIVA"));
    }

    @Test
    void deve_retornar422_ao_cadastrar_com_payload_invalido() throws Exception {
        mockMvc.perform(post("/api/v1/contas-recorrentes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"descricao\":\"\",\"valorPadrao\":0}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void deve_retornar200_ao_listar_contas_recorrentes() throws Exception {
        when(listarUseCase.listar(any(), any())).thenReturn(List.of(CONTA));

        mockMvc.perform(get("/api/v1/contas-recorrentes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contasRecorrentes[0].id").value(ID.toString()));
    }

    @Test
    void deve_retornar200_ao_listar_filtrando_por_status() throws Exception {
        when(listarUseCase.listar(eq(StatusContaRecorrente.ATIVA), any())).thenReturn(List.of(CONTA));

        mockMvc.perform(get("/api/v1/contas-recorrentes").param("status", "ATIVA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contasRecorrentes[0].status").value("ATIVA"));
    }

    @Test
    void deve_retornar200_ao_editar_conta_recorrente() throws Exception {
        when(editarUseCase.editar(eq(ID), any(), any())).thenReturn(CONTA);

        mockMvc.perform(put("/api/v1/contas-recorrentes/{id}", ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()));
    }

    @Test
    void deve_retornar404_ao_editar_conta_inexistente() throws Exception {
        when(editarUseCase.editar(eq(ID), any(), any()))
                .thenThrow(new ContaRecorrenteNaoEncontradaException(ID));

        mockMvc.perform(put("/api/v1/contas-recorrentes/{id}", ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_VALIDO))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void deve_retornar200_ao_atualizar_status() throws Exception {
        when(atualizarStatusUseCase.atualizar(eq(ID), any(), any())).thenReturn(CONTA);

        mockMvc.perform(patch("/api/v1/contas-recorrentes/{id}/status", ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PAUSADA\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void deve_retornar404_ao_atualizar_status_de_conta_inexistente() throws Exception {
        when(atualizarStatusUseCase.atualizar(eq(ID), any(), any()))
                .thenThrow(new ContaRecorrenteNaoEncontradaException(ID));

        mockMvc.perform(patch("/api/v1/contas-recorrentes/{id}/status", ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PAUSADA\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deve_retornar204_ao_remover_conta_recorrente() throws Exception {
        mockMvc.perform(delete("/api/v1/contas-recorrentes/{id}", ID))
                .andExpect(status().isNoContent());
    }

    @Test
    void deve_retornar404_ao_remover_conta_inexistente() throws Exception {
        doThrow(new ContaRecorrenteNaoEncontradaException(ID)).when(removerUseCase).remover(eq(ID), any());

        mockMvc.perform(delete("/api/v1/contas-recorrentes/{id}", ID))
                .andExpect(status().isNotFound());
    }

    @Test
    void deve_retornar200_com_despesas_geradas_ao_chamar_gerar() throws Exception {
        Despesa gerada = DespesasDeTeste.despesa(UUID.randomUUID(), "Financiamento do Carro", new BigDecimal("1335.50"),
                StatusDespesa.PENDENTE, YearMonth.of(2026, 8), CategoriaDespesa.FINANCIAMENTO, USUARIO_ID, ID);
        when(gerarLancamentosUseCase.gerar(eq(YearMonth.of(2026, 8)), any())).thenReturn(List.of(gerada));

        mockMvc.perform(post("/api/v1/contas-recorrentes/gerar").param("competencia", "2026-08"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.despesas[0].contaRecorrenteId").value(ID.toString()));
    }

    @Test
    void deve_retornar400_quando_competencia_ausente_ao_gerar() throws Exception {
        mockMvc.perform(post("/api/v1/contas-recorrentes/gerar"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deve_retornar400_quando_competencia_invalida_ao_gerar() throws Exception {
        mockMvc.perform(post("/api/v1/contas-recorrentes/gerar").param("competencia", "agosto-2026"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deve_retornar200_com_despesas_geradas_ao_chamar_gerar_todos() throws Exception {
        Despesa gerada = DespesasDeTeste.despesa(UUID.randomUUID(), "Financiamento do Carro", new BigDecimal("1335.50"),
                StatusDespesa.PENDENTE, YearMonth.of(2026, 8), CategoriaDespesa.FINANCIAMENTO, USUARIO_ID, ID);
        when(gerarLoteLancamentosUseCase.gerarTodos(eq(ID), any())).thenReturn(List.of(gerada));

        mockMvc.perform(post("/api/v1/contas-recorrentes/{id}/gerar-todos", ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.despesas[0].contaRecorrenteId").value(ID.toString()));
    }

    @Test
    void deve_retornar200_com_lista_vazia_ao_chamar_gerar_todos_para_conta_pausada() throws Exception {
        when(gerarLoteLancamentosUseCase.gerarTodos(eq(ID), any())).thenReturn(List.of());

        mockMvc.perform(post("/api/v1/contas-recorrentes/{id}/gerar-todos", ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.despesas").isEmpty());
    }

    @Test
    void deve_retornar404_ao_chamar_gerar_todos_para_conta_inexistente() throws Exception {
        when(gerarLoteLancamentosUseCase.gerarTodos(eq(ID), any()))
                .thenThrow(new ContaRecorrenteNaoEncontradaException(ID));

        mockMvc.perform(post("/api/v1/contas-recorrentes/{id}/gerar-todos", ID))
                .andExpect(status().isNotFound());
    }

    @Test
    void deve_retornar200_com_historico_de_valores() throws Exception {
        HistoricoValorContaRecorrente registro = new HistoricoValorContaRecorrente(
                UUID.randomUUID(), ID, new BigDecimal("39.90"), LocalDate.of(2026, 1, 10), null);
        when(consultarHistoricoValorUseCase.consultar(eq(ID), any())).thenReturn(List.of(registro));

        mockMvc.perform(get("/api/v1/contas-recorrentes/{id}/historico-valores", ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.historico[0].valor").value(39.90));
    }

    @Test
    void deve_retornar404_ao_consultar_historico_de_conta_inexistente() throws Exception {
        when(consultarHistoricoValorUseCase.consultar(eq(ID), any()))
                .thenThrow(new ContaRecorrenteNaoEncontradaException(ID));

        mockMvc.perform(get("/api/v1/contas-recorrentes/{id}/historico-valores", ID))
                .andExpect(status().isNotFound());
    }

    @Test
    void deve_retornar200_com_resumo_de_contas_recorrentes() throws Exception {
        ResumoContasRecorrentes resumo = new ResumoContasRecorrentes(new BigDecimal("180.00"),
                List.of(new TotalPorFormaPagamento(null, null, new BigDecimal("180.00"))));
        when(consultarResumoUseCase.consultar(any())).thenReturn(resumo);

        mockMvc.perform(get("/api/v1/contas-recorrentes/resumo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMensalRecorrente").value(180.00));
    }

    @Test
    void deve_calcular_proxima_cobranca_com_a_data_de_sao_paulo_quando_cadastra() throws Exception {
        when(cadastrarUseCase.cadastrar(any(), any())).thenReturn(CONTA);

        mockMvc.perform(post("/api/v1/contas-recorrentes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.proximaCobranca").value("2026-04-10"));
    }

    @Test
    void deve_calcular_proxima_cobranca_com_a_data_de_sao_paulo_quando_lista() throws Exception {
        when(listarUseCase.listar(any(), any())).thenReturn(List.of(CONTA));

        mockMvc.perform(get("/api/v1/contas-recorrentes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contasRecorrentes[0].proximaCobranca").value("2026-04-10"));
    }

    @Test
    void deve_calcular_proxima_cobranca_com_a_data_de_sao_paulo_quando_edita() throws Exception {
        when(editarUseCase.editar(eq(ID), any(), any())).thenReturn(CONTA);

        mockMvc.perform(put("/api/v1/contas-recorrentes/{id}", ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proximaCobranca").value("2026-04-10"));
    }

    @Test
    void deve_calcular_proxima_cobranca_com_a_data_de_sao_paulo_quando_troca_status() throws Exception {
        when(atualizarStatusUseCase.atualizar(eq(ID), any(), any())).thenReturn(CONTA);

        mockMvc.perform(patch("/api/v1/contas-recorrentes/{id}/status", ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ATIVA\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proximaCobranca").value("2026-04-10"));
    }

    @Test
    void deve_retornar200_com_proximas_cobrancas() throws Exception {
        ProximaCobranca proxima = new ProximaCobranca(CONTA, LocalDate.of(2026, 1, 15));
        when(consultarProximasCobrancasUseCase.consultar(eq(7), any()))
                .thenReturn(new ProximasCobrancas(List.of(proxima)));

        mockMvc.perform(get("/api/v1/contas-recorrentes/proximas-cobrancas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proximasCobrancas[0].contaRecorrenteId").value(ID.toString()))
                .andExpect(jsonPath("$.proximasCobrancas[0].proximaCobranca").value("2026-01-15"))
                .andExpect(jsonPath("$.quantidade").value(1))
                .andExpect(jsonPath("$.total").value(1335.50));
    }

    @Test
    void deve_retornar200_com_quantidade_e_total_zero_quando_nao_ha_cobrancas() throws Exception {
        when(consultarProximasCobrancasUseCase.consultar(eq(30), any()))
                .thenReturn(new ProximasCobrancas(List.of()));

        mockMvc.perform(get("/api/v1/contas-recorrentes/proximas-cobrancas").param("dias", "30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proximasCobrancas").isEmpty())
                .andExpect(jsonPath("$.quantidade").value(0))
                .andExpect(jsonPath("$.total").value(0.00));
    }

    @Test
    void deve_retornar422_quando_dias_fora_de_1_a_366() throws Exception {
        for (String dias : List.of("0", "367")) {
            mockMvc.perform(get("/api/v1/contas-recorrentes/proximas-cobrancas").param("dias", dias))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.status").value(422))
                    .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("dias: ")));
        }
    }

    @Test
    void deve_retornar400_quando_dias_nao_e_inteiro() throws Exception {
        mockMvc.perform(get("/api/v1/contas-recorrentes/proximas-cobrancas").param("dias", "sete"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parâmetro inválido: dias"));
    }

    @Test
    void deve_retornar422_quando_vigencia_esta_fora_do_limite() throws Exception {
        var erro = new br.com.rpx.pactumapi.domain.exception.RegraDeNegocioException("A vigência deve estar entre 2000-01 e 2100-12");
        when(cadastrarUseCase.cadastrar(any(), any())).thenThrow(erro);
        when(editarUseCase.editar(any(), any(), any())).thenThrow(erro);
        when(gerarLoteLancamentosUseCase.gerarTodos(any(), any())).thenThrow(erro);

        for (var requisicao : List.of(
                post("/api/v1/contas-recorrentes").contentType(MediaType.APPLICATION_JSON).content(PAYLOAD_VALIDO),
                put("/api/v1/contas-recorrentes/{id}", ID).contentType(MediaType.APPLICATION_JSON).content(PAYLOAD_VALIDO),
                post("/api/v1/contas-recorrentes/{id}/gerar-todos", ID))) {
            mockMvc.perform(requisicao)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.message").value(erro.getMessage()));
        }
    }
}
