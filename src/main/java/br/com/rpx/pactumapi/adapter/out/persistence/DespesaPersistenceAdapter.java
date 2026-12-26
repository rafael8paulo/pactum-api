package br.com.rpx.pactumapi.adapter.out.persistence;

import br.com.rpx.pactumapi.adapter.out.persistence.repository.DespesaJpaRepository;
import br.com.rpx.pactumapi.adapter.out.persistence.repository.TotalPorCompetencia;
import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import br.com.rpx.pactumapi.domain.port.out.BuscarDespesasPort;
import br.com.rpx.pactumapi.domain.port.out.RemoverDespesaPort;
import br.com.rpx.pactumapi.domain.port.out.SalvarDespesaPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
@RequiredArgsConstructor
public class DespesaPersistenceAdapter implements SalvarDespesaPort, BuscarDespesasPort, RemoverDespesaPort {

    private final DespesaJpaRepository repository;

    @Override
    public Despesa salvar(Despesa despesa) {
        var entity = DespesaPersistenceMapper.toEntity(despesa);
        return DespesaPersistenceMapper.toDomain(repository.save(entity));
    }

    @Override
    public List<Despesa> salvarTodas(List<Despesa> despesas) {
        var entities = despesas.stream().map(DespesaPersistenceMapper::toEntity).toList();
        return repository.saveAll(entities).stream().map(DespesaPersistenceMapper::toDomain).toList();
    }

    @Override
    public Optional<Despesa> buscarPorId(UUID id) {
        return repository.findById(id).map(DespesaPersistenceMapper::toDomain);
    }

    @Override
    public List<Despesa> buscarPorFiltros(YearMonth competencia, CategoriaDespesa categoria, StatusDespesa status, UUID usuarioId) {
        return repository.findByFiltros(
                competencia.atDay(1),
                categoria != null ? categoria.name() : null,
                status != null ? status.name() : null,
                usuarioId
        ).stream().map(DespesaPersistenceMapper::toDomain).toList();
    }

    @Override
    public List<Despesa> buscarPendentesComVencimentoEm(Collection<LocalDate> datas, UUID usuarioId) {
        return repository.findByUsuarioIdAndStatusAndDataVencimentoIn(usuarioId, StatusDespesa.PENDENTE.name(), datas)
                .stream().map(DespesaPersistenceMapper::toDomain).toList();
    }

    @Override
    public void remover(UUID id) {
        repository.deleteById(id);
    }

    @Override
    public Map<YearMonth, BigDecimal> totaisPorCompetencia(YearMonth de, YearMonth ate, UUID usuarioId) {
        return TotalPorCompetencia.paraMapa(
                repository.somarPorCompetencia(de.atDay(1), ate.atEndOfMonth(), usuarioId));
    }

    @Override
    public Set<YearMonth> competenciasGeradas(UUID contaRecorrenteId) {
        return repository.buscarCompetenciasGeradas(contaRecorrenteId).stream()
                .map(YearMonth::from)
                .collect(Collectors.toSet());
    }

    @Override
    public Set<UUID> contasComDespesaGerada(YearMonth competencia, UUID usuarioId) {
        return repository.buscarContasComDespesaGerada(competencia.atDay(1), usuarioId);
    }
}
