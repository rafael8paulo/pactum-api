package br.com.rpx.pactumapi.domain.model;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;

public record AlertaMeta(UUID usuarioId, long chatId, TipoAlerta tipo, YearMonth competencia,
                         BigDecimal valorMeta, BigDecimal economizado) {

    public boolean atingida() {
        return economizado.compareTo(valorMeta) >= 0;
    }
}
