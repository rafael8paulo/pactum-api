package br.com.rpx.pactumapi.domain.port.in;

import br.com.rpx.pactumapi.domain.model.ConfiguracaoInicial;

import java.util.UUID;

public interface ConsultarConfiguracaoInicialUseCase {
    ConfiguracaoInicial consultar(UUID usuarioId);
}
