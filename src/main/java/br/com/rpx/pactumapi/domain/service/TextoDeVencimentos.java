package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.domain.model.AvisoDeVencimentos;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.DespesaAVencer;
import br.com.rpx.pactumapi.domain.model.MomentoVencimento;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public final class TextoDeVencimentos {

    /** Mantém a mensagem abaixo do limite de tamanho do Telegram. */
    private static final int MAXIMO_DE_ITENS = 30;
    private static final Locale PT_BR = new Locale("pt", "BR");
    private static final DateTimeFormatter DIA_E_MES = DateTimeFormatter.ofPattern("dd/MM");

    private TextoDeVencimentos() {}

    public static String de(AvisoDeVencimentos aviso) {
        List<DespesaAVencer> itens = aviso.itens();
        StringBuilder texto = new StringBuilder("🔔 Contas a pagar");
        MomentoVencimento bloco = null;
        for (DespesaAVencer item : itens.subList(0, Math.min(itens.size(), MAXIMO_DE_ITENS))) {
            if (item.momento() != bloco) {
                bloco = item.momento();
                texto.append("\n\n").append(bloco.titulo());
            }
            texto.append('\n').append(linha(item.despesa()));
        }
        texto.append("\n\nTotal: ").append(reais(total(itens)));
        return texto.append(excedente(itens.size() - MAXIMO_DE_ITENS)).toString();
    }

    private static String linha(Despesa despesa) {
        return "• %s — %s (%s)".formatted(
                despesa.descricao(), reais(despesa.valor()), DIA_E_MES.format(despesa.dataVencimento()));
    }

    private static BigDecimal total(List<DespesaAVencer> itens) {
        return itens.stream()
                .map(item -> item.despesa().valor())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String excedente(int quantidade) {
        if (quantidade <= 0) {
            return "";
        }
        return "\n… e mais " + quantidade + (quantidade == 1 ? " despesa" : " despesas");
    }

    private static String reais(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(PT_BR).format(valor);
    }
}
