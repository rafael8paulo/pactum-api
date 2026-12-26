package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.domain.model.AlertaMeta;
import br.com.rpx.pactumapi.domain.model.MetaEconomia;
import br.com.rpx.pactumapi.domain.model.RegistroAlerta;
import br.com.rpx.pactumapi.domain.model.ResumoMensal;
import br.com.rpx.pactumapi.domain.model.SituacaoAlerta;
import br.com.rpx.pactumapi.domain.model.TipoAlerta;
import br.com.rpx.pactumapi.domain.model.VinculoTelegram;
import br.com.rpx.pactumapi.domain.port.in.ConsultarResumoMensalUseCase;
import br.com.rpx.pactumapi.domain.port.out.BuscarMetaEconomiaPort;
import br.com.rpx.pactumapi.domain.port.out.RegistroAlertaPort;
import br.com.rpx.pactumapi.domain.port.out.VinculoTelegramPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertasDeMetaServiceTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);
    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);

    @Mock VinculoTelegramPort vinculoPort;
    @Mock RegistroAlertaPort registroPort;
    @Mock BuscarMetaEconomiaPort metaPort;
    @Mock ConsultarResumoMensalUseCase resumoUseCase;
    @Mock AvisoDeVencimentosService avisoDeVencimentos;

    private final UUID usuarioId = UUID.randomUUID();

    private AlertasDeMetaService service() {
        return new AlertasDeMetaService(vinculoPort, registroPort, metaPort, resumoUseCase, avisoDeVencimentos,
                Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), FUSO));
    }

    private void conectadoEm(String instante) {
        when(vinculoPort.buscarPorUsuario(usuarioId))
                .thenReturn(Optional.of(new VinculoTelegram(usuarioId, 42L, Instant.parse(instante), null)));
    }

    private void meta(YearMonth competencia, String valor) {
        lenient().when(metaPort.buscarPorCompetencia(competencia, usuarioId)).thenReturn(Optional.of(
                new MetaEconomia(UUID.randomUUID(), competencia, new BigDecimal(valor), usuarioId)));
    }

    private void resumo(YearMonth competencia, String receitas, String despesas) {
        BigDecimal r = new BigDecimal(receitas);
        BigDecimal d = new BigDecimal(despesas);
        lenient().when(resumoUseCase.consultar(competencia, usuarioId))
                .thenReturn(new ResumoMensal(competencia, r, d, r.subtract(d)));
    }

    private void jaAvisado(YearMonth competencia, SituacaoAlerta situacao) {
        lenient().when(registroPort.buscar(usuarioId, competencia))
                .thenReturn(Optional.of(new RegistroAlerta(usuarioId, competencia, situacao, null)));
    }

    private List<AlertaMeta> alertas() {
        return service().alertasDevidos(usuarioId);
    }

    @Test
    void deve_avisar_quando_o_saldo_cai_abaixo_da_meta() {
        conectadoEm("2026-12-01T12:00:00Z");
        meta(DEZEMBRO, "1000.00");
        resumo(DEZEMBRO, "1500.00", "700.00");

        assertThat(alertas()).singleElement().satisfies(alerta -> {
            assertThat(alerta.tipo()).isEqualTo(TipoAlerta.ABAIXO);
            assertThat(alerta.economizado()).isEqualByComparingTo("800.00");
            assertThat(TextoDeAlerta.de(alerta).replace('\u00a0', ' '))
                    .contains("dezembro de 2026", "Meta: R$ 1.000,00", "Economizado: R$ 800,00", "Faltam: R$ 200,00");
        });
    }

    @Test
    void nao_deve_repetir_enquanto_continua_abaixo() {
        conectadoEm("2026-12-01T12:00:00Z");
        meta(DEZEMBRO, "1000.00");
        resumo(DEZEMBRO, "1500.00", "700.00");
        jaAvisado(DEZEMBRO, SituacaoAlerta.ABAIXO);

        assertThat(alertas()).isEmpty();
    }

    @Test
    void nao_deve_avisar_quando_o_mes_nao_tem_receita() {
        conectadoEm("2026-12-01T12:00:00Z");
        meta(DEZEMBRO, "1000.00");
        resumo(DEZEMBRO, "0", "300.00");

        assertThat(alertas()).isEmpty();
    }

    @Test
    void nao_deve_avisar_quando_o_mes_nao_tem_meta() {
        conectadoEm("2026-12-01T12:00:00Z");

        assertThat(alertas()).isEmpty();
    }

    @Test
    void deve_avisar_quando_volta_a_alcancar_a_meta() {
        conectadoEm("2026-12-01T12:00:00Z");
        meta(DEZEMBRO, "1000.00");
        resumo(DEZEMBRO, "1500.00", "500.00");
        jaAvisado(DEZEMBRO, SituacaoAlerta.ABAIXO);

        assertThat(alertas()).singleElement().satisfies(alerta -> {
            assertThat(alerta.tipo()).isEqualTo(TipoAlerta.ALCANCADA);
            assertThat(TextoDeAlerta.de(alerta)).contains("voltou a alcançar");
        });
    }

    @Test
    void nao_deve_avisar_quando_nunca_ficou_abaixo() {
        conectadoEm("2026-12-01T12:00:00Z");
        meta(DEZEMBRO, "1000.00");
        resumo(DEZEMBRO, "2000.00", "500.00");

        assertThat(alertas()).isEmpty();
    }

    @Test
    void deve_avisar_de_novo_quando_cai_depois_de_recuperar() {
        conectadoEm("2026-12-01T12:00:00Z");
        meta(DEZEMBRO, "1000.00");
        resumo(DEZEMBRO, "1500.00", "700.00");
        jaAvisado(DEZEMBRO, SituacaoAlerta.ALCANCADA);

        assertThat(alertas()).extracting(AlertaMeta::tipo).containsExactly(TipoAlerta.ABAIXO);
    }

    @Test
    void deve_enviar_o_fechamento_do_mes_anterior() {
        conectadoEm("2026-11-05T12:00:00Z");
        meta(NOVEMBRO, "1000.00");
        resumo(NOVEMBRO, "2000.00", "850.00");

        assertThat(alertas()).singleElement().satisfies(alerta -> {
            assertThat(alerta.tipo()).isEqualTo(TipoAlerta.FECHAMENTO);
            assertThat(alerta.competencia()).isEqualTo(NOVEMBRO);
            assertThat(TextoDeAlerta.de(alerta).replace('\u00a0', ' '))
                    .contains("novembro de 2026: meta atingida", "Economizado: R$ 1.150,00");
        });
    }

    @Test
    void deve_informar_quando_a_meta_do_mes_anterior_nao_foi_atingida() {
        conectadoEm("2026-11-05T12:00:00Z");
        meta(NOVEMBRO, "1000.00");
        resumo(NOVEMBRO, "900.00", "1000.00");

        assertThat(TextoDeAlerta.de(alertas().get(0))).contains("não atingida");
    }

    @Test
    void nao_deve_repetir_o_fechamento() {
        conectadoEm("2026-11-05T12:00:00Z");
        meta(NOVEMBRO, "1000.00");
        when(registroPort.buscar(usuarioId, NOVEMBRO)).thenReturn(Optional.of(
                new RegistroAlerta(usuarioId, NOVEMBRO, null, Instant.parse("2026-12-01T11:00:00Z"))));

        assertThat(alertas()).isEmpty();
    }

    @Test
    void nao_deve_enviar_fechamento_de_mes_encerrado_antes_da_conexao() {
        conectadoEm("2026-12-01T12:00:00Z");
        meta(NOVEMBRO, "1000.00");

        assertThat(alertas()).isEmpty();
    }

    @Test
    void deve_considerar_o_fuso_de_sao_paulo_na_data_da_conexao() {
        // 1º de dezembro em UTC, mas ainda 30 de novembro em São Paulo
        conectadoEm("2026-12-01T01:00:00Z");
        meta(NOVEMBRO, "1000.00");
        resumo(NOVEMBRO, "2000.00", "850.00");

        assertThat(alertas()).extracting(AlertaMeta::tipo).containsExactly(TipoAlerta.FECHAMENTO);
    }

    @Test
    void nao_deve_haver_alerta_para_quem_desconectou() {
        when(vinculoPort.buscarPorUsuario(usuarioId)).thenReturn(Optional.empty());

        assertThat(alertas()).isEmpty();
    }

    @Test
    void deve_registrar_a_situacao_avisada() {
        service().registrarEnvio(new AlertaMeta(usuarioId, 42L, TipoAlerta.ABAIXO, DEZEMBRO,
                BigDecimal.TEN, BigDecimal.ONE));

        verify(registroPort).salvar(new RegistroAlerta(usuarioId, DEZEMBRO, SituacaoAlerta.ABAIXO, null));
    }

    @Test
    void deve_registrar_o_fechamento_sem_apagar_a_situacao() {
        jaAvisado(NOVEMBRO, SituacaoAlerta.ALCANCADA);

        service().registrarEnvio(new AlertaMeta(usuarioId, 42L, TipoAlerta.FECHAMENTO, NOVEMBRO,
                BigDecimal.TEN, BigDecimal.TEN));

        verify(registroPort).salvar(new RegistroAlerta(usuarioId, NOVEMBRO, SituacaoAlerta.ALCANCADA,
                Instant.parse("2026-12-10T12:00:00Z")));
    }
}
