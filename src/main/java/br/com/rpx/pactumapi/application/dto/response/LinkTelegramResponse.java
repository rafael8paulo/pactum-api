package br.com.rpx.pactumapi.application.dto.response;

import java.time.Instant;

public record LinkTelegramResponse(String url, Instant expiraEm) {}
