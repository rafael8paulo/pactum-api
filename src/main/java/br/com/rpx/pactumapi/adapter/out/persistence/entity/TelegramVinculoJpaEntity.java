package br.com.rpx.pactumapi.adapter.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "telegram_vinculos")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class TelegramVinculoJpaEntity {

    @Id
    @Column(name = "usuario_id", nullable = false, updatable = false)
    private UUID usuarioId;

    @Column(name = "chat_id", nullable = false, unique = true)
    private long chatId;

    @Column(name = "conectado_em", nullable = false)
    private Instant conectadoEm;

    @Column(name = "ultima_verificacao")
    private LocalDate ultimaVerificacao;
}
