package br.com.rpx.pactumapi.application.dto.response;

import java.time.Instant;

public record VinculoTelegramResponse(boolean disponivel, boolean conectado, Instant conectadoEm) {}
