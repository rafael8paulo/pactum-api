package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.domain.model.AlertaMeta;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class TextoDeAlerta {

    private static final Locale PT_BR = new Locale("pt", "BR");
    private static final DateTimeFormatter MES = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", PT_BR);

    private TextoDeAlerta() {}

    public static String de(AlertaMeta alerta) {
        String mes = MES.format(alerta.competencia());
        String valores = "Meta: " + reais(alerta.valorMeta()) + "\nEconomizado: " + reais(alerta.economizado());
        return switch (alerta.tipo()) {
            case ABAIXO -> "⚠️ O saldo de " + mes + " está abaixo da meta.\n\n" + valores
                    + "\nFaltam: " + reais(alerta.valorMeta().subtract(alerta.economizado()));
            case ALCANCADA -> "✅ Você voltou a alcançar a meta de " + mes + ".\n\n" + valores;
            case FECHAMENTO -> "📊 Fechamento de " + mes + ": meta "
                    + (alerta.atingida() ? "atingida." : "não atingida.") + "\n\n" + valores;
        };
    }

    private static String reais(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(PT_BR).format(valor);
    }
}
