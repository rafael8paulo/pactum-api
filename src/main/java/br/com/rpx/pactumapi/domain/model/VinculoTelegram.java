package br.com.rpx.pactumapi.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record VinculoTelegram(UUID usuarioId, long chatId, Instant conectadoEm, LocalDate ultimaVerificacao) {}
