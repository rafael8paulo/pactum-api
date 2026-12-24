package br.com.rpx.pactumapi.domain.port.in;

import br.com.rpx.pactumapi.domain.model.LinkTelegram;

import java.util.UUID;

public interface GerarCodigoTelegramUseCase {
    LinkTelegram gerar(UUID usuarioId);
}
