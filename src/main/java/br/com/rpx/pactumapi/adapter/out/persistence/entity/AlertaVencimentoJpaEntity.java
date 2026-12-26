package br.com.rpx.pactumapi.adapter.out.persistence.entity;

import br.com.rpx.pactumapi.domain.model.MomentoVencimento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.springframework.data.domain.Persistable;

import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * {@link Persistable} porque a chave é atribuída: sem isso, cada gravação faria um SELECT antes.
 */
@Entity
@Table(name = "alertas_vencimento")
@IdClass(AlertaVencimentoJpaEntity.Chave.class)
@Getter
@NoArgsConstructor
public class AlertaVencimentoJpaEntity implements Persistable<AlertaVencimentoJpaEntity.Chave> {

    @Id
    @Column(name = "despesa_id", nullable = false, updatable = false)
    private UUID despesaId;

    @Id
    @Column(name = "data_vencimento", nullable = false, updatable = false)
    private LocalDate dataVencimento;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private MomentoVencimento momento;

    @Column(name = "enviado_em", nullable = false)
    private Instant enviadoEm;

    /** Só declara a chave estrangeira com remoção em cascata no esquema criado pelas entidades. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "despesa_id", insertable = false, updatable = false,
            foreignKey = @ForeignKey(name = "alertas_vencimento_despesa_fk"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private DespesaJpaEntity despesa;

    @Transient
    private boolean nova = true;

    public AlertaVencimentoJpaEntity(UUID despesaId, LocalDate dataVencimento, MomentoVencimento momento,
                                     Instant enviadoEm) {
        this.despesaId = despesaId;
        this.dataVencimento = dataVencimento;
        this.momento = momento;
        this.enviadoEm = enviadoEm;
    }

    @Override
    public Chave getId() {
        return new Chave(despesaId, dataVencimento, momento);
    }

    @Override
    public boolean isNew() {
        return nova;
    }

    @PostLoad
    @PostPersist
    void marcarGravada() {
        nova = false;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Chave implements Serializable {
        private UUID despesaId;
        private LocalDate dataVencimento;
        private MomentoVencimento momento;
    }
}
