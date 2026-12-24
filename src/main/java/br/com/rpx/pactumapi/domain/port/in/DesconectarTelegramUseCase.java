package br.com.rpx.pactumapi.domain.port.in;

import java.util.UUID;

public interface DesconectarTelegramUseCase {
    void desconectar(UUID usuarioId);
}
