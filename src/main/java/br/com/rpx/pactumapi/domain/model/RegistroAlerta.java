package br.com.rpx.pactumapi.domain.model;

import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;

/** O que já foi avisado a um usuário sobre a meta de uma competência. */
public record RegistroAlerta(UUID usuarioId, YearMonth competencia, SituacaoAlerta situacao,
                             Instant fechamentoEnviadoEm) {

    public static RegistroAlerta vazio(UUID usuarioId, YearMonth competencia) {
        return new RegistroAlerta(usuarioId, competencia, null, null);
    }

    public RegistroAlerta comSituacao(SituacaoAlerta nova) {
        return new RegistroAlerta(usuarioId, competencia, nova, fechamentoEnviadoEm);
    }

    public RegistroAlerta comFechamentoEnviado(Instant quando) {
        return new RegistroAlerta(usuarioId, competencia, situacao, quando);
    }
}
