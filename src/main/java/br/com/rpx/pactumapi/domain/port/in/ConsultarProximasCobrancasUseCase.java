package br.com.rpx.pactumapi.domain.port.in;

import br.com.rpx.pactumapi.domain.model.ProximasCobrancas;

import java.util.UUID;

public interface ConsultarProximasCobrancasUseCase {
    ProximasCobrancas consultar(int dias, UUID usuarioId);
}
