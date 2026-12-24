package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.domain.exception.RegraDeNegocioException;
import br.com.rpx.pactumapi.domain.model.ResumoMensal;
import br.com.rpx.pactumapi.domain.port.out.BuscarDespesasPort;
import br.com.rpx.pactumapi.domain.port.out.BuscarReceitasPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResumoServiceTest {

    @Mock BuscarReceitasPort buscarReceitasPort;
    @Mock BuscarDespesasPort buscarDespesasPort;
    @InjectMocks ResumoService service;

    private final UUID usuarioId = UUID.randomUUID();

    @Test
    void deve_retornar_resumo_com_totais_e_saldo_corretos() {
        YearMonth competencia = YearMonth.of(2025, 7);
        when(buscarReceitasPort.totaisPorCompetencia(competencia, competencia, usuarioId))
                .thenReturn(Map.of(competencia, new BigDecimal("5000.00")));
        when(buscarDespesasPort.totaisPorCompetencia(competencia, competencia, usuarioId))
                .thenReturn(Map.of(competencia, new BigDecimal("3000.00")));

        ResumoMensal resumo = service.consultar(competencia, usuarioId);

        assertThat(resumo.totalReceitas()).isEqualByComparingTo("5000.00");
        assertThat(resumo.totalDespesas()).isEqualByComparingTo("3000.00");
        assertThat(resumo.saldo()).isEqualByComparingTo("2000.00");
    }

    @Test
    void deve_retornar_zeros_para_mes_sem_lancamentos() {
        YearMonth competencia = YearMonth.of(2025, 1);

        ResumoMensal resumo = service.consultar(competencia, usuarioId);

        assertThat(resumo.totalReceitas()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(resumo.totalDespesas()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(resumo.saldo()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void deve_retornar_historico_com_12_meses() {

        List<ResumoMensal> historico = service.consultar(2025, usuarioId);

        assertThat(historico).hasSize(12);
        assertThat(historico.get(0).competencia()).isEqualTo(YearMonth.of(2025, 1));
        assertThat(historico.get(11).competencia()).isEqualTo(YearMonth.of(2025, 12));
    }

    @Test
    void deve_retornar_historico_zerado_quando_sem_lancamentos() {

        List<ResumoMensal> historico = service.consultar(2020, usuarioId);

        assertThat(historico).hasSize(12);
        assertThat(historico.stream().map(ResumoMensal::saldo))
                .allMatch(s -> s.compareTo(BigDecimal.ZERO) == 0);
    }

    @Test
    void serie_atravessa_o_ano_e_preenche_meses_vazios() {
        YearMonth novembro = YearMonth.of(2025, 11);
        YearMonth abril = YearMonth.of(2026, 4);
        when(buscarReceitasPort.totaisPorCompetencia(novembro, abril, usuarioId))
                .thenReturn(Map.of(YearMonth.of(2026, 1), new BigDecimal("10.00")));

        List<ResumoMensal> serie = service.consultarSerie(novembro, abril, usuarioId);

        assertThat(serie).extracting(ResumoMensal::competencia).containsExactly(novembro, YearMonth.of(2025, 12),
                YearMonth.of(2026, 1), YearMonth.of(2026, 2), YearMonth.of(2026, 3), abril);
        assertThat(serie.get(2).saldo()).isEqualByComparingTo("10.00");
        assertThat(serie.get(0).saldo()).isEqualByComparingTo("0");
    }

    @Test
    void serie_aceita_24_meses_e_recusa_25() {
        YearMonth de = YearMonth.of(2024, 1);

        assertThat(service.consultarSerie(de, YearMonth.of(2025, 12), usuarioId)).hasSize(24);
        assertThatThrownBy(() -> service.consultarSerie(de, YearMonth.of(2026, 1), usuarioId))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void serie_recusa_intervalo_invertido_ou_fora_dos_anos_aceitos() {
        assertThatThrownBy(() -> service.consultarSerie(YearMonth.of(2026, 2), YearMonth.of(2026, 1), usuarioId))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.consultarSerie(YearMonth.of(1999, 12), YearMonth.of(2000, 1), usuarioId))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.consultarSerie(YearMonth.of(2100, 12), YearMonth.of(2101, 1), usuarioId))
                .isInstanceOf(RegraDeNegocioException.class);
    }
}
