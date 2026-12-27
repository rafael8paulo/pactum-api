package br.com.rpx.pactumapi.domain.model;

import br.com.rpx.pactumapi.domain.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public record ContaRecorrente(
        UUID id,
        String descricao,
        BigDecimal valorPadrao,
        CategoriaDespesa categoria,
        Integer diaVencimento,
        YearMonth competenciaInicio,
        YearMonth competenciaFim,
        StatusContaRecorrente status,
        UUID usuarioId,
        FrequenciaCobranca frequencia,
        UUID formaPagamentoId,
        LocalDate dataBaseCobranca
) {
    private static final int ESCALA_MONETARIA = 2;
    public static final YearMonth VIGENCIA_MINIMA = YearMonth.of(2000, 1);
    public static final YearMonth VIGENCIA_MAXIMA = YearMonth.of(2100, 12);
    public static final int MAXIMO_COMPETENCIAS_VIGENCIA = 600;

    public ContaRecorrente {
        if (competenciaFim != null && competenciaFim.isBefore(competenciaInicio)) {
            throw new RegraDeNegocioException("competenciaFim não pode ser anterior a competenciaInicio");
        }
        if (dataBaseCobranca != null && competenciaInicio != null
                && !YearMonth.from(dataBaseCobranca).equals(competenciaInicio)) {
            throw new RegraDeNegocioException("dataBaseCobranca deve estar dentro do mês de competenciaInicio");
        }
    }

    /**
     * Chamada explicitamente na escrita e na geração em lote. Não fica no construtor para que
     * contas antigas fora do limite continuem podendo ser lidas, desativadas e corrigidas.
     */
    public void validarLimiteDeVigencia() {
        if (foraDoIntervalo(competenciaInicio) || (competenciaFim != null && foraDoIntervalo(competenciaFim))) {
            throw new RegraDeNegocioException(
                    "A vigência deve estar entre %s e %s".formatted(VIGENCIA_MINIMA, VIGENCIA_MAXIMA));
        }
        if (competenciaFim != null
                && ChronoUnit.MONTHS.between(competenciaInicio, competenciaFim) >= MAXIMO_COMPETENCIAS_VIGENCIA) {
            throw new RegraDeNegocioException(
                    "A vigência deve ter no máximo %d competências".formatted(MAXIMO_COMPETENCIAS_VIGENCIA));
        }
    }

    private static boolean foraDoIntervalo(YearMonth competencia) {
        return competencia.isBefore(VIGENCIA_MINIMA) || competencia.isAfter(VIGENCIA_MAXIMA);
    }

    public boolean cobreCompetencia(YearMonth competencia) {
        boolean apósInicio = !competencia.isBefore(competenciaInicio);
        boolean antesDoFim = competenciaFim == null || !competencia.isAfter(competenciaFim);
        return apósInicio && antesDoFim;
    }

    public Optional<LocalDate> proximaCobranca(LocalDate hoje) {
        if (status != StatusContaRecorrente.ATIVA) {
            return Optional.empty();
        }
        return datasDeCobrancaAPartirDe(hoje).findFirst();
    }

    /** Datas de cobrança no intervalo fechado, limitadas à competência de fim. */
    public List<LocalDate> cobrancasEntre(LocalDate de, LocalDate ate) {
        if (status != StatusContaRecorrente.ATIVA) {
            return List.of();
        }
        return datasDeCobrancaAPartirDe(de)
                .takeWhile(data -> !data.isAfter(ate) && !aposFimDaVigencia(data))
                .toList();
    }

    private Stream<LocalDate> datasDeCobrancaAPartirDe(LocalDate de) {
        return IntStream.iterate(0, ordem -> ordem + 1)
                .mapToObj(this::dataDaCobranca)
                .dropWhile(data -> data.isBefore(de));
    }

    // Parte sempre da data-base: somar sobre a data anterior perderia o dia (31/01, 28/02, 28/03).
    private LocalDate dataDaCobranca(int ordem) {
        return switch (frequencia) {
            case SEMANAL -> dataBaseCobranca.plusWeeks(ordem);
            case MENSAL -> dataBaseCobranca.plusMonths(ordem);
            case TRIMESTRAL -> dataBaseCobranca.plusMonths(ordem * 3L);
            case ANUAL -> dataBaseCobranca.plusYears(ordem);
        };
    }

    private boolean aposFimDaVigencia(LocalDate data) {
        return competenciaFim != null && YearMonth.from(data).isAfter(competenciaFim);
    }

    public BigDecimal custoMensal() {
        return switch (frequencia) {
            case MENSAL -> valorPadrao.setScale(ESCALA_MONETARIA, RoundingMode.HALF_UP);
            case TRIMESTRAL -> valorPadrao.divide(BigDecimal.valueOf(3), ESCALA_MONETARIA, RoundingMode.HALF_UP);
            case ANUAL -> valorPadrao.divide(BigDecimal.valueOf(12), ESCALA_MONETARIA, RoundingMode.HALF_UP);
            case SEMANAL -> valorPadrao.multiply(BigDecimal.valueOf(52))
                    .divide(BigDecimal.valueOf(12), ESCALA_MONETARIA, RoundingMode.HALF_UP);
        };
    }
}
