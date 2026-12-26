package br.com.rpx.pactumapi.domain.model;

import java.time.LocalDate;
import java.time.YearMonth;

/** Ponto único do vencimento que o sistema aplica quando ninguém escolhe uma data. */
public final class VencimentoPadrao {

    private VencimentoPadrao() {}

    /** @param conta conta recorrente vinculada à despesa, ou {@code null} */
    public static LocalDate para(ContaRecorrente conta, YearMonth competencia) {
        if (conta == null || conta.diaVencimento() == null) {
            return CalendarioBancario.quintoDiaUtil(competencia);
        }
        return competencia.atDay(Math.min(conta.diaVencimento(), competencia.lengthOfMonth()));
    }
}
