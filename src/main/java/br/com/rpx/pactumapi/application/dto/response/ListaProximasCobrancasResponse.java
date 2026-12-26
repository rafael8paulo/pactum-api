package br.com.rpx.pactumapi.application.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record ListaProximasCobrancasResponse(
        List<ProximaCobrancaResponse> proximasCobrancas,
        int quantidade,
        BigDecimal total
) {}
