package br.com.rpx.pactumapi.domain.model;

import java.time.Instant;
import java.util.UUID;

/** Só o hash do código é guardado; o código em si vai apenas no link entregue ao usuário. */
public record CodigoTelegram(UUID usuarioId, String hash, Instant expiraEm) {}
