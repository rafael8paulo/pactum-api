package br.com.rpx.pactumapi.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;

class CalendarioBancarioTest {

    @ParameterizedTest
    @CsvSource({
            "2027-01, 2027-01-08", // feriado no começo do mês
            "2025-03, 2025-03-11", // Carnaval
            "2027-04, 2027-04-07", // a Sexta-feira Santa de março não interfere
            "2027-05, 2027-05-07", // mês que começa no fim de semana
            "2026-06, 2026-06-08", // Corpus Christi
            "2027-02, 2027-02-05",
            "2026-01, 2026-01-08"
    })
    void deve_calcular_o_quinto_dia_util_quando_recebe_a_competencia(YearMonth competencia, LocalDate esperado) {
        assertThat(CalendarioBancario.quintoDiaUtil(competencia)).isEqualTo(esperado);
    }

    @Test
    void deve_considerar_consciencia_negra_feriado_somente_a_partir_de_2024() {
        assertThat(CalendarioBancario.ehDiaUtil(LocalDate.of(2023, 11, 20))).isTrue();
        assertThat(CalendarioBancario.ehDiaUtil(LocalDate.of(2024, 11, 20))).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "2027-01-01", "2027-04-21", "2027-09-07", "2027-10-12", "2027-11-02", "2027-11-15",
            "2026-05-01", "2026-12-25", "2027-02-08", "2027-02-09", "2027-03-26", "2027-05-27",
            "2027-01-02", "2027-01-03"})
    void deve_recusar_o_dia_quando_e_feriado_ou_fim_de_semana(LocalDate dia) {
        assertThat(CalendarioBancario.ehDiaUtil(dia)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"2027-02-10", "2027-03-25", "2027-01-25"})
    void deve_aceitar_o_dia_quando_nao_ha_feriado_nacional(LocalDate dia) {
        assertThat(CalendarioBancario.ehDiaUtil(dia)).isTrue();
    }
}
