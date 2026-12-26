package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.ContaRecorrente;
import br.com.rpx.pactumapi.domain.model.FormaPagamento;
import br.com.rpx.pactumapi.domain.model.FrequenciaCobranca;
import br.com.rpx.pactumapi.domain.model.ProximaCobranca;
import br.com.rpx.pactumapi.domain.model.ProximasCobrancas;
import br.com.rpx.pactumapi.domain.model.ResumoContasRecorrentes;
import br.com.rpx.pactumapi.domain.model.StatusContaRecorrente;
import br.com.rpx.pactumapi.domain.model.TipoFormaPagamento;
import br.com.rpx.pactumapi.domain.port.out.BuscarContasRecorrentesPort;
import br.com.rpx.pactumapi.domain.port.out.BuscarFormasPagamentoPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResumoContasRecorrentesServiceTest {

    @Mock BuscarContasRecorrentesPort buscarContasRecorrentesPort;
    @Mock BuscarFormasPagamentoPort buscarFormasPagamentoPort;

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final LocalDate HOJE = LocalDate.of(2026, 4, 10);

    private ResumoContasRecorrentesService service;

    private final UUID usuarioId = UUID.randomUUID();

    @BeforeEach
    void criarServico() {
        service = new ResumoContasRecorrentesService(buscarContasRecorrentesPort, buscarFormasPagamentoPort,
                Clock.fixed(HOJE.atTime(12, 0).atZone(FUSO).toInstant(), FUSO));
    }

    private ContaRecorrente contaFixture(BigDecimal valor, FrequenciaCobranca frequencia, UUID formaPagamentoId) {
        return new ContaRecorrente(UUID.randomUUID(), "Assinatura", valor, CategoriaDespesa.LAZER, null,
                YearMonth.of(2026, 1), null, StatusContaRecorrente.ATIVA, usuarioId,
                frequencia, formaPagamentoId, LocalDate.of(2026, 1, 1));
    }

    @Test
    void deve_somar_custo_mensal_equivalente_das_contas_ativas() {
        when(buscarContasRecorrentesPort.buscarPorFiltros(StatusContaRecorrente.ATIVA, usuarioId)).thenReturn(List.of(
                contaFixture(new BigDecimal("50.00"), FrequenciaCobranca.MENSAL, null),
                contaFixture(new BigDecimal("1200.00"), FrequenciaCobranca.ANUAL, null),
                contaFixture(new BigDecimal("90.00"), FrequenciaCobranca.TRIMESTRAL, null)
        ));

        ResumoContasRecorrentes resumo = service.consultar(usuarioId);

        assertThat(resumo.totalMensalRecorrente()).isEqualByComparingTo("180.00");
    }

    @Test
    void deve_retornar_zero_quando_nao_ha_contas_recorrentes() {
        when(buscarContasRecorrentesPort.buscarPorFiltros(StatusContaRecorrente.ATIVA, usuarioId)).thenReturn(List.of());

        ResumoContasRecorrentes resumo = service.consultar(usuarioId);

        assertThat(resumo.totalMensalRecorrente()).isEqualByComparingTo("0");
        assertThat(resumo.porFormaPagamento()).isEmpty();
    }

    @Test
    void deve_agrupar_total_por_forma_de_pagamento() {
        UUID formaX = UUID.randomUUID();
        UUID formaY = UUID.randomUUID();
        when(buscarContasRecorrentesPort.buscarPorFiltros(StatusContaRecorrente.ATIVA, usuarioId)).thenReturn(List.of(
                contaFixture(new BigDecimal("30.00"), FrequenciaCobranca.MENSAL, formaX),
                contaFixture(new BigDecimal("30.00"), FrequenciaCobranca.MENSAL, formaX),
                contaFixture(new BigDecimal("20.00"), FrequenciaCobranca.MENSAL, formaY)
        ));
        when(buscarFormasPagamentoPort.listarPorUsuario(usuarioId)).thenReturn(List.of(
                new FormaPagamento(formaX, "X", TipoFormaPagamento.CARTAO_CREDITO, null, usuarioId),
                new FormaPagamento(formaY, "Y", TipoFormaPagamento.CONTA_CORRENTE, null, usuarioId)));

        ResumoContasRecorrentes resumo = service.consultar(usuarioId);

        assertThat(resumo.porFormaPagamento()).hasSize(2);
        assertThat(resumo.porFormaPagamento()).anySatisfy(total -> {
            assertThat(total.formaPagamentoId()).isEqualTo(formaX);
            assertThat(total.nomeFormaPagamento()).isEqualTo("X");
            assertThat(total.totalMensal()).isEqualByComparingTo("60.00");
        });
        assertThat(resumo.porFormaPagamento()).anySatisfy(total -> {
            assertThat(total.formaPagamentoId()).isEqualTo(formaY);
            assertThat(total.totalMensal()).isEqualByComparingTo("20.00");
        });
    }

    @Test
    void deve_agrupar_contas_sem_forma_de_pagamento_com_chave_nula() {
        when(buscarContasRecorrentesPort.buscarPorFiltros(StatusContaRecorrente.ATIVA, usuarioId)).thenReturn(List.of(
                contaFixture(new BigDecimal("10.00"), FrequenciaCobranca.MENSAL, null)
        ));

        ResumoContasRecorrentes resumo = service.consultar(usuarioId);

        assertThat(resumo.porFormaPagamento()).hasSize(1);
        assertThat(resumo.porFormaPagamento().get(0).formaPagamentoId()).isNull();
        assertThat(resumo.porFormaPagamento().get(0).totalMensal()).isEqualByComparingTo("10.00");
    }

    @Test
    void deve_incluir_as_duas_pontas_do_prazo_e_excluir_o_dia_seguinte() {
        contasAtivas(
                mensal("Hoje", "10.00", HOJE),
                mensal("Limite", "40.00", HOJE.plusDays(7)),
                mensal("Fora", "60.00", HOJE.plusDays(8)));

        ProximasCobrancas resultado = service.consultar(7, usuarioId);

        assertThat(resultado.itens()).extracting(item -> item.contaRecorrente().descricao())
                .containsExactly("Hoje", "Limite");
        assertThat(resultado.quantidade()).isEqualTo(2);
        assertThat(resultado.total()).isEqualTo(new BigDecimal("50.00"));
    }

    @Test
    void deve_repetir_a_conta_uma_vez_por_cobranca_e_somar_todas() {
        contasAtivas(conta("Diarista", "20.00", FrequenciaCobranca.SEMANAL, HOJE, null));

        ProximasCobrancas resultado = service.consultar(30, usuarioId);

        assertThat(resultado.itens()).extracting(ProximaCobranca::data).containsExactly(
                HOJE, HOJE.plusWeeks(1), HOJE.plusWeeks(2), HOJE.plusWeeks(3), HOJE.plusWeeks(4));
        assertThat(resultado.quantidade()).isEqualTo(5);
        assertThat(resultado.total()).isEqualTo(new BigDecimal("100.00"));
    }

    @Test
    void deve_somar_centavos_sem_perda() {
        contasAtivas(
                mensal("A", "39.90", HOJE.plusDays(1)),
                mensal("B", "55.10", HOJE.plusDays(3)),
                mensal("C", "120.05", HOJE.plusDays(6)));

        ProximasCobrancas resultado = service.consultar(7, usuarioId);

        assertThat(resultado.total()).isEqualTo(new BigDecimal("215.05"));
    }

    @Test
    void deve_ordenar_por_data_descricao_e_id() {
        ContaRecorrente depois = mensal("Academia", "10.00", HOJE.plusDays(2));
        ContaRecorrente segundaPorDescricao = mensal("Streaming", "10.00", HOJE.plusDays(1));
        ContaRecorrente idMaior = comId(new UUID(0, 2), mensal("Internet", "10.00", HOJE.plusDays(1)));
        ContaRecorrente idMenor = comId(new UUID(0, 1), mensal("Internet", "10.00", HOJE.plusDays(1)));
        contasAtivas(depois, segundaPorDescricao, idMaior, idMenor);

        ProximasCobrancas resultado = service.consultar(7, usuarioId);

        assertThat(resultado.itens()).extracting(ProximaCobranca::contaRecorrente)
                .containsExactly(idMenor, idMaior, segundaPorDescricao, depois);
    }

    @Test
    void deve_desconsiderar_cobranca_posterior_a_competencia_de_fim() {
        contasAtivas(conta("Curso", "70.00", FrequenciaCobranca.MENSAL,
                LocalDate.of(2026, 1, 5), YearMonth.of(2026, 4)));

        ProximasCobrancas resultado = service.consultar(30, usuarioId);

        assertThat(resultado.itens()).isEmpty();
        assertThat(resultado.quantidade()).isZero();
        assertThat(resultado.total()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void deve_retornar_vazio_com_total_zero_quando_nao_ha_contas() {
        contasAtivas();

        ProximasCobrancas resultado = service.consultar(30, usuarioId);

        assertThat(resultado.itens()).isEmpty();
        assertThat(resultado.total()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void deve_considerar_hoje_no_fuso_de_sao_paulo() {
        // 02:00 UTC do dia 11 ainda é dia 10 em São Paulo.
        service = new ResumoContasRecorrentesService(buscarContasRecorrentesPort, buscarFormasPagamentoPort,
                Clock.fixed(Instant.parse("2026-04-11T02:00:00Z"), FUSO));
        contasAtivas(mensal("Hoje", "10.00", HOJE));

        assertThat(service.consultar(7, usuarioId).itens()).extracting(ProximaCobranca::data).containsExactly(HOJE);
    }

    private void contasAtivas(ContaRecorrente... contas) {
        when(buscarContasRecorrentesPort.buscarPorFiltros(StatusContaRecorrente.ATIVA, usuarioId))
                .thenReturn(List.of(contas));
    }

    private ContaRecorrente mensal(String descricao, String valor, LocalDate dataBaseCobranca) {
        return conta(descricao, valor, FrequenciaCobranca.MENSAL, dataBaseCobranca, null);
    }

    private ContaRecorrente conta(String descricao, String valor, FrequenciaCobranca frequencia,
                                  LocalDate dataBaseCobranca, YearMonth competenciaFim) {
        return new ContaRecorrente(UUID.randomUUID(), descricao, new BigDecimal(valor), CategoriaDespesa.LAZER, null,
                YearMonth.from(dataBaseCobranca), competenciaFim, StatusContaRecorrente.ATIVA, usuarioId,
                frequencia, null, dataBaseCobranca);
    }

    private ContaRecorrente comId(UUID id, ContaRecorrente conta) {
        return new ContaRecorrente(id, conta.descricao(), conta.valorPadrao(), conta.categoria(),
                conta.diaVencimento(), conta.competenciaInicio(), conta.competenciaFim(), conta.status(),
                conta.usuarioId(), conta.frequencia(), conta.formaPagamentoId(), conta.dataBaseCobranca());
    }
}
