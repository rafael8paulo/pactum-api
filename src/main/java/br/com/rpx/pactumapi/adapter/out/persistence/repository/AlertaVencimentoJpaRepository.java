package br.com.rpx.pactumapi.adapter.out.persistence.repository;

import br.com.rpx.pactumapi.adapter.out.persistence.entity.AlertaVencimentoJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AlertaVencimentoJpaRepository
        extends JpaRepository<AlertaVencimentoJpaEntity, AlertaVencimentoJpaEntity.Chave> {

    List<AlertaVencimentoJpaEntity> findByDespesaIdIn(Collection<UUID> despesaIds);
}
