package br.com.rpx.pactumapi.domain.port.in;

import br.com.rpx.pactumapi.domain.model.SituacaoTelegram;

import java.util.UUID;

public interface ConsultarVinculoTelegramUseCase {
    SituacaoTelegram consultar(UUID usuarioId);
}
