package br.com.rpx.pactumapi.adapter.out.persistence.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Linha das consultas que somam valores por mês. */
public interface TotalPorCompetencia {
    LocalDate getCompetencia();
    BigDecimal getTotal();

    static Map<YearMonth, BigDecimal> paraMapa(List<TotalPorCompetencia> linhas) {
        return linhas.stream().collect(Collectors.toMap(
                linha -> YearMonth.from(linha.getCompetencia()), TotalPorCompetencia::getTotal, BigDecimal::add));
    }
}
