package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.config.UseCase;
import br.com.rpx.pactumapi.domain.exception.RegraDeNegocioException;
import br.com.rpx.pactumapi.domain.model.ResumoMensal;
import br.com.rpx.pactumapi.domain.port.in.ConsultarHistoricoAnualUseCase;
import br.com.rpx.pactumapi.domain.port.in.ConsultarResumoMensalUseCase;
import br.com.rpx.pactumapi.domain.port.in.ConsultarSerieMensalUseCase;
import br.com.rpx.pactumapi.domain.port.out.BuscarDespesasPort;
import br.com.rpx.pactumapi.domain.port.out.BuscarReceitasPort;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

@UseCase
@RequiredArgsConstructor
public class ResumoService implements ConsultarResumoMensalUseCase, ConsultarHistoricoAnualUseCase,
        ConsultarSerieMensalUseCase {

    static final int MAXIMO_DE_MESES = 24;
    private static final int ANO_MINIMO = 2000;
    private static final int ANO_MAXIMO = 2100;

    private final BuscarReceitasPort buscarReceitasPort;
    private final BuscarDespesasPort buscarDespesasPort;

    @Override
    public ResumoMensal consultar(YearMonth competencia, UUID usuarioId) {
        return resumir(competencia, competencia, usuarioId).get(0);
    }

    @Override
    public List<ResumoMensal> consultar(int ano, UUID usuarioId) {
        return resumir(YearMonth.of(ano, 1), YearMonth.of(ano, 12), usuarioId);
    }

    @Override
    public List<ResumoMensal> consultarSerie(YearMonth de, YearMonth ate, UUID usuarioId) {
        if (de.getYear() < ANO_MINIMO || ate.getYear() > ANO_MAXIMO) {
            throw new RegraDeNegocioException("O intervalo deve ficar entre os anos " + ANO_MINIMO + " e " + ANO_MAXIMO);
        }
        if (de.isAfter(ate)) {
            throw new RegraDeNegocioException("O mês inicial deve ser anterior ou igual ao mês final");
        }
        if (quantidadeDeMeses(de, ate) > MAXIMO_DE_MESES) {
            throw new RegraDeNegocioException("O intervalo deve ter no máximo " + MAXIMO_DE_MESES + " meses");
        }
        return resumir(de, ate, usuarioId);
    }

    /** Sempre duas consultas, qualquer que seja o número de meses. */
    private List<ResumoMensal> resumir(YearMonth de, YearMonth ate, UUID usuarioId) {
        Map<YearMonth, BigDecimal> receitas = buscarReceitasPort.totaisPorCompetencia(de, ate, usuarioId);
        Map<YearMonth, BigDecimal> despesas = buscarDespesasPort.totaisPorCompetencia(de, ate, usuarioId);
        return Stream.iterate(de, mes -> mes.plusMonths(1))
                .limit(quantidadeDeMeses(de, ate))
                .map(mes -> {
                    BigDecimal totalReceitas = receitas.getOrDefault(mes, BigDecimal.ZERO);
                    BigDecimal totalDespesas = despesas.getOrDefault(mes, BigDecimal.ZERO);
                    return new ResumoMensal(mes, totalReceitas, totalDespesas, totalReceitas.subtract(totalDespesas));
                })
                .toList();
    }

    private static long quantidadeDeMeses(YearMonth de, YearMonth ate) {
        return ChronoUnit.MONTHS.between(de, ate) + 1;
    }
}
