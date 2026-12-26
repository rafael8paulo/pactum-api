package br.com.rpx.pactumapi.adapter.out.persistence.repository;

import br.com.rpx.pactumapi.adapter.out.persistence.entity.DespesaJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface DespesaJpaRepository extends JpaRepository<DespesaJpaEntity, UUID> {

    @Query("""
            SELECT d FROM DespesaJpaEntity d
            WHERE d.competencia = :competencia
              AND d.usuarioId = :usuarioId
              AND (:categoria IS NULL OR d.categoria = :categoria)
              AND (:status IS NULL OR d.status = :status)
            ORDER BY d.dataVencimento, d.descricao
            """)
    List<DespesaJpaEntity> findByFiltros(
            @Param("competencia") LocalDate competencia,
            @Param("categoria") String categoria,
            @Param("status") String status,
            @Param("usuarioId") UUID usuarioId
    );

    @Query("""
            SELECT x.competencia AS competencia, SUM(x.valor) AS total FROM DespesaJpaEntity x
            WHERE x.usuarioId = :usuarioId
              AND x.competencia BETWEEN :de AND :ate
            GROUP BY x.competencia
            """)
    List<TotalPorCompetencia> somarPorCompetencia(
            @Param("de") LocalDate de,
            @Param("ate") LocalDate ate,
            @Param("usuarioId") UUID usuarioId
    );

    @Query("SELECT DISTINCT d.competencia FROM DespesaJpaEntity d WHERE d.contaRecorrenteId = :contaRecorrenteId")
    List<LocalDate> buscarCompetenciasGeradas(@Param("contaRecorrenteId") UUID contaRecorrenteId);

    @Query("""
            SELECT DISTINCT d.contaRecorrenteId FROM DespesaJpaEntity d
            WHERE d.usuarioId = :usuarioId
              AND d.competencia = :competencia
              AND d.contaRecorrenteId IS NOT NULL
            """)
    Set<UUID> buscarContasComDespesaGerada(
            @Param("competencia") LocalDate competencia,
            @Param("usuarioId") UUID usuarioId
    );

    List<DespesaJpaEntity> findByUsuarioIdAndStatusAndDataVencimentoIn(
            UUID usuarioId, String status, Collection<LocalDate> datas);
}
