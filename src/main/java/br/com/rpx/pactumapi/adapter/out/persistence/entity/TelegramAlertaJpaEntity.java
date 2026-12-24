package br.com.rpx.pactumapi.adapter.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import br.com.rpx.pactumapi.domain.model.SituacaoAlerta;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "telegram_alertas")
@IdClass(TelegramAlertaJpaEntity.Chave.class)
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class TelegramAlertaJpaEntity {

    @Id
    @Column(name = "usuario_id", nullable = false, updatable = false)
    private UUID usuarioId;

    @Id
    @Column(nullable = false, updatable = false)
    private LocalDate competencia;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private SituacaoAlerta situacao;

    @Column(name = "fechamento_enviado_em")
    private Instant fechamentoEnviadoEm;

    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Chave implements Serializable {
        private UUID usuarioId;
        private LocalDate competencia;
    }
}
