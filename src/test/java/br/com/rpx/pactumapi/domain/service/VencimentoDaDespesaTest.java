package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.domain.exception.ContaRecorrenteNaoEncontradaException;
import br.com.rpx.pactumapi.domain.exception.RegraDeNegocioException;
import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.ContaRecorrente;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.FrequenciaCobranca;
import br.com.rpx.pactumapi.domain.model.StatusContaRecorrente;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import br.com.rpx.pactumapi.domain.port.out.BuscarContasRecorrentesPort;
import br.com.rpx.pactumapi.domain.port.out.BuscarDespesasPort;
import br.com.rpx.pactumapi.domain.port.out.RemoverDespesaPort;
import br.com.rpx.pactumapi.domain.port.out.SalvarDespesaPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VencimentoDaDespesaTest {

    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth FEVEREIRO = YearMonth.of(2027, 2);
    private static final YearMonth ABRIL = YearMonth.of(2027, 4);
    private static final YearMonth MAIO = YearMonth.of(2027, 5);

    @Mock SalvarDespesaPort salvarPort;
    @Mock BuscarDespesasPort buscarPort;
    @Mock RemoverDespesaPort removerPort;
    @Mock BuscarContasRecorrentesPort contasPort;
    @InjectMocks DespesaService service;

    private final UUID usuarioId = UUID.randomUUID();
    private final UUID contaId = UUID.randomUUID();

    private Despesa entrada(YearMonth competencia, LocalDate vencimento) {
        return new Despesa(null, "Aluguel", new BigDecimal("1200.00"), StatusDespesa.PENDENTE, competencia,
                CategoriaDespesa.OUTROS, null, null, vencimento, vencimento == null);
    }

    private Despesa gravada(YearMonth competencia, UUID conta, LocalDate vencimento, boolean automatico) {
        return new Despesa(UUID.randomUUID(), "Aluguel", new BigDecimal("1200.00"), StatusDespesa.PENDENTE,
                competencia, CategoriaDespesa.OUTROS, usuarioId, conta, vencimento, automatico);
    }

    private ContaRecorrente conta(Integer dia, UUID dono) {
        return new ContaRecorrente(contaId, "Aluguel", new BigDecimal("1200.00"), CategoriaDespesa.OUTROS, dia,
                JANEIRO, null, StatusContaRecorrente.ATIVA, dono, FrequenciaCobranca.MENSAL, null, null);
    }

    private Despesa editar(Despesa existente, YearMonth competencia, LocalDate vencimento) {
        when(buscarPort.buscarPorId(existente.id())).thenReturn(Optional.of(existente));
        when(salvarPort.salvar(any())).thenAnswer(inv -> inv.getArgument(0));
        return service.editar(existente.id(), entrada(competencia, vencimento), usuarioId);
    }

    private Despesa cadastrar(Despesa despesa) {
        when(salvarPort.salvar(any())).thenAnswer(inv -> inv.getArgument(0));
        return service.cadastrar(despesa, usuarioId);
    }

    @Test
    void deve_aplicar_o_quinto_dia_util_quando_cadastra_sem_data() {
        Despesa salva = cadastrar(entrada(JANEIRO, null));

        assertThat(salva.dataVencimento()).isEqualTo(LocalDate.of(2027, 1, 8));
        assertThat(salva.vencimentoAutomatico()).isTrue();
    }

    @Test
    void deve_gravar_a_data_informada_quando_cadastra_com_data() {
        Despesa salva = cadastrar(entrada(YearMonth.of(2027, 3), LocalDate.of(2027, 4, 10)));

        assertThat(salva.dataVencimento()).isEqualTo(LocalDate.of(2027, 4, 10));
        assertThat(salva.vencimentoAutomatico()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"2000-01-01", "2100-12-31"})
    void deve_aceitar_a_data_quando_esta_no_limite_do_intervalo(LocalDate data) {
        assertThat(cadastrar(entrada(JANEIRO, data)).dataVencimento()).isEqualTo(data);
    }

    @ParameterizedTest
    @ValueSource(strings = {"1999-12-31", "2101-01-01"})
    void deve_recusar_sem_gravar_quando_a_data_esta_fora_do_intervalo(LocalDate data) {
        assertThatThrownBy(() -> service.cadastrar(entrada(JANEIRO, data), usuarioId))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O vencimento deve estar entre 01/01/2000 e 31/12/2100");
        verify(salvarPort, never()).salvar(any());
    }

    @Test
    void deve_recusar_a_edicao_quando_a_data_esta_fora_do_intervalo() {
        Despesa existente = gravada(JANEIRO, null, LocalDate.of(2027, 1, 8), true);
        when(buscarPort.buscarPorId(existente.id())).thenReturn(Optional.of(existente));

        assertThatThrownBy(() -> service.editar(existente.id(), entrada(JANEIRO, LocalDate.of(2101, 1, 1)), usuarioId))
                .isInstanceOf(RegraDeNegocioException.class);
        verify(salvarPort, never()).salvar(any());
    }

    @Test
    void deve_recalcular_quando_a_data_automatica_muda_de_competencia() {
        Despesa salva = editar(gravada(JANEIRO, null, LocalDate.of(2027, 1, 8), true), FEVEREIRO, null);

        assertThat(salva.dataVencimento()).isEqualTo(LocalDate.of(2027, 2, 5));
        assertThat(salva.vencimentoAutomatico()).isTrue();
    }

    @Test
    void deve_preservar_a_data_escolhida_quando_muda_de_competencia() {
        Despesa salva = editar(gravada(JANEIRO, null, LocalDate.of(2027, 1, 20), false), FEVEREIRO, null);

        assertThat(salva.dataVencimento()).isEqualTo(LocalDate.of(2027, 1, 20));
        assertThat(salva.vencimentoAutomatico()).isFalse();
    }

    @Test
    void deve_manter_a_data_quando_a_competencia_nao_muda() {
        Despesa salva = editar(gravada(JANEIRO, contaId, LocalDate.of(2027, 1, 10), true), JANEIRO, null);

        assertThat(salva.dataVencimento()).isEqualTo(LocalDate.of(2027, 1, 10));
    }

    @Test
    void deve_marcar_como_escolhida_quando_a_data_enviada_e_igual_ao_padrao() {
        LocalDate padrao = LocalDate.of(2027, 1, 8);

        Despesa salva = editar(gravada(JANEIRO, null, padrao, true), JANEIRO, padrao);

        assertThat(salva.vencimentoAutomatico()).isFalse();
    }

    @Test
    void deve_usar_o_dia_atual_da_conta_quando_a_recorrente_muda_de_competencia() {
        when(contasPort.buscarPorId(contaId)).thenReturn(Optional.of(conta(15, usuarioId)));

        Despesa salva = editar(gravada(ABRIL, contaId, LocalDate.of(2027, 4, 10), true), MAIO, null);

        assertThat(salva.dataVencimento()).isEqualTo(LocalDate.of(2027, 5, 15));
    }

    @Test
    void deve_manter_a_data_e_a_origem_quando_muda_o_status() {
        Despesa existente = gravada(JANEIRO, null, LocalDate.of(2027, 1, 20), false);
        when(buscarPort.buscarPorId(existente.id())).thenReturn(Optional.of(existente));
        when(salvarPort.salvar(any())).thenAnswer(inv -> inv.getArgument(0));

        Despesa salva = service.atualizar(existente.id(), StatusDespesa.PAGA, usuarioId);

        assertThat(salva.dataVencimento()).isEqualTo(LocalDate.of(2027, 1, 20));
        assertThat(salva.vencimentoAutomatico()).isFalse();
    }

    @Test
    void deve_consultar_o_padrao_pelo_dia_da_conta() {
        when(contasPort.buscarPorId(contaId)).thenReturn(Optional.of(conta(31, usuarioId)));

        assertThat(service.consultarVencimentoPadrao(ABRIL, contaId, usuarioId))
                .isEqualTo(LocalDate.of(2027, 4, 30));
        assertThat(service.consultarVencimentoPadrao(JANEIRO, null, usuarioId))
                .isEqualTo(LocalDate.of(2027, 1, 8));
    }

    @Test
    void deve_recusar_o_padrao_quando_a_conta_e_de_outro_usuario() {
        when(contasPort.buscarPorId(contaId)).thenReturn(Optional.of(conta(10, UUID.randomUUID())));

        assertThatThrownBy(() -> service.consultarVencimentoPadrao(ABRIL, contaId, usuarioId))
                .isInstanceOf(ContaRecorrenteNaoEncontradaException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "10|2027-04|2027-04-10", // sábado
            "31|2027-04|2027-04-30",
            "31|2027-02|2027-02-28",
            "-|2027-02|2027-02-05"})
    void deve_gerar_com_o_vencimento_da_conta(String caso) {
        String[] partes = caso.split("\\|");
        Integer dia = partes[0].equals("-") ? null : Integer.valueOf(partes[0]);

        Despesa gerada = GeradorDespesaRecorrente.gerar(conta(dia, usuarioId), YearMonth.parse(partes[1]));

        assertThat(gerada.dataVencimento()).isEqualTo(LocalDate.parse(partes[2]));
        assertThat(gerada.vencimentoAutomatico()).isTrue();
    }

    @Test
    void deve_dar_a_cada_competencia_o_vencimento_do_seu_mes_quando_gera_em_lote() {
        var lote = new GerarLoteLancamentosRecorrentesService(contasPort, buscarPort, salvarPort);
        ContaRecorrente conta = new ContaRecorrente(contaId, "Aluguel", BigDecimal.TEN, CategoriaDespesa.OUTROS, 31,
                JANEIRO, ABRIL, StatusContaRecorrente.ATIVA, usuarioId, FrequenciaCobranca.MENSAL, null, null);
        when(contasPort.buscarPorIdParaAtualizacao(contaId)).thenReturn(Optional.of(conta));
        when(buscarPort.competenciasGeradas(contaId)).thenReturn(Set.of());
        when(salvarPort.salvarTodas(any())).thenAnswer(inv -> inv.getArgument(0));

        List<Despesa> geradas = lote.gerarTodos(contaId, usuarioId);

        assertThat(geradas).extracting(Despesa::dataVencimento).containsExactly(
                LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 28),
                LocalDate.of(2027, 3, 31), LocalDate.of(2027, 4, 30));
    }
}
