package br.com.rpx.pactumapi.adapter.out.persistence.repository;

import br.com.rpx.pactumapi.adapter.out.persistence.entity.TelegramCodigoJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface TelegramCodigoJpaRepository extends JpaRepository<TelegramCodigoJpaEntity, UUID> {

    Optional<TelegramCodigoJpaEntity> findByHash(String hash);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from TelegramCodigoJpaEntity c where c.hash = :hash and c.expiraEm > :agora")
    int apagarValido(@Param("hash") String hash, @Param("agora") Instant agora);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from TelegramCodigoJpaEntity c where c.usuarioId = :usuarioId")
    void apagarDoUsuario(@Param("usuarioId") UUID usuarioId);
}
