package br.com.rpx.pactumapi.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public record ProximasCobrancas(List<ProximaCobranca> itens) {

    private static final int ESCALA_MONETARIA = 2;

    public ProximasCobrancas {
        itens = List.copyOf(itens);
    }

    public int quantidade() {
        return itens.size();
    }

    public BigDecimal total() {
        return itens.stream()
                .map(item -> item.contaRecorrente().valorPadrao())
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(ESCALA_MONETARIA, RoundingMode.HALF_UP);
    }
}
