package br.com.rpx.pactumapi.adapter.out.persistence.repository;

import br.com.rpx.pactumapi.adapter.out.persistence.entity.TelegramVinculoJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface TelegramVinculoJpaRepository extends JpaRepository<TelegramVinculoJpaEntity, UUID> {

    @Query("select v from TelegramVinculoJpaEntity v "
            + "where v.ultimaVerificacao is null or v.ultimaVerificacao < :dia")
    List<TelegramVinculoJpaEntity> semVerificacaoDesde(@Param("dia") LocalDate dia);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update TelegramVinculoJpaEntity v set v.ultimaVerificacao = :dia where v.usuarioId = :usuarioId")
    void registrarVerificacao(@Param("usuarioId") UUID usuarioId, @Param("dia") LocalDate dia);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from TelegramVinculoJpaEntity v where v.usuarioId = :usuarioId or v.chatId = :chatId")
    void apagarDoUsuarioOuDoChat(@Param("usuarioId") UUID usuarioId, @Param("chatId") long chatId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from TelegramVinculoJpaEntity v where v.usuarioId = :usuarioId")
    void apagarDoUsuario(@Param("usuarioId") UUID usuarioId);
}
