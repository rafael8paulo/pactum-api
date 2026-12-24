package br.com.rpx.pactumapi.adapter.out.persistence.repository;

import br.com.rpx.pactumapi.adapter.out.persistence.entity.TelegramAlertaJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TelegramAlertaJpaRepository
        extends JpaRepository<TelegramAlertaJpaEntity, TelegramAlertaJpaEntity.Chave> {
}
