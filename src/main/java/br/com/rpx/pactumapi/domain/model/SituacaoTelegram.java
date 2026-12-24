package br.com.rpx.pactumapi.domain.model;

import java.time.Instant;

public record SituacaoTelegram(boolean disponivel, boolean conectado, Instant conectadoEm) {}
