package br.com.rpx.pactumapi.domain.port.out;

import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface BuscarDespesasPort {
    Optional<Despesa> buscarPorId(UUID id);
    List<Despesa> buscarPorFiltros(YearMonth competencia, CategoriaDespesa categoria, StatusDespesa status, UUID usuarioId);
    /** Meses sem despesa não aparecem no mapa. */
    Map<YearMonth, BigDecimal> totaisPorCompetencia(YearMonth de, YearMonth ate, UUID usuarioId);
    Set<YearMonth> competenciasGeradas(UUID contaRecorrenteId);
    Set<UUID> contasComDespesaGerada(YearMonth competencia, UUID usuarioId);
    List<Despesa> buscarPendentesComVencimentoEm(Collection<LocalDate> datas, UUID usuarioId);
}
