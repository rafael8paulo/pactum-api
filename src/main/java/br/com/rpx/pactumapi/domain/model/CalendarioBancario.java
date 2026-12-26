package br.com.rpx.pactumapi.domain.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.MonthDay;
import java.time.YearMonth;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Calendário bancário nacional: feriados estaduais e municipais não entram. */
public final class CalendarioBancario {

    private static final int ORDEM_DO_DIA_UTIL_PADRAO = 5;
    private static final int ANO_INICIAL_CONSCIENCIA_NEGRA = 2024;
    private static final MonthDay CONSCIENCIA_NEGRA = MonthDay.of(Month.NOVEMBER, 20);

    private static final Set<MonthDay> FERIADOS_FIXOS = Set.of(
            MonthDay.of(Month.JANUARY, 1),
            MonthDay.of(Month.APRIL, 21),
            MonthDay.of(Month.MAY, 1),
            MonthDay.of(Month.SEPTEMBER, 7),
            MonthDay.of(Month.OCTOBER, 12),
            MonthDay.of(Month.NOVEMBER, 2),
            MonthDay.of(Month.NOVEMBER, 15),
            MonthDay.of(Month.DECEMBER, 25));

    /** Segunda e terça de Carnaval, Sexta-feira Santa e Corpus Christi, em dias a partir da Páscoa. */
    private static final int[] FERIADOS_MOVEIS = {-48, -47, -2, 60};

    private CalendarioBancario() {}

    public static boolean ehDiaUtil(LocalDate dia) {
        return dia.getDayOfWeek() != DayOfWeek.SATURDAY
                && dia.getDayOfWeek() != DayOfWeek.SUNDAY
                && !ehFeriado(dia);
    }

    public static LocalDate quintoDiaUtil(YearMonth competencia) {
        return Stream.iterate(competencia.atDay(1), dia -> dia.plusDays(1))
                .filter(CalendarioBancario::ehDiaUtil)
                .skip(ORDEM_DO_DIA_UTIL_PADRAO - 1L)
                .findFirst()
                .orElseThrow();
    }

    private static boolean ehFeriado(LocalDate dia) {
        MonthDay mesEDia = MonthDay.from(dia);
        if (FERIADOS_FIXOS.contains(mesEDia)) {
            return true;
        }
        if (dia.getYear() >= ANO_INICIAL_CONSCIENCIA_NEGRA && CONSCIENCIA_NEGRA.equals(mesEDia)) {
            return true;
        }
        LocalDate pascoa = pascoa(dia.getYear());
        return IntStream.of(FERIADOS_MOVEIS).anyMatch(distancia -> pascoa.plusDays(distancia).equals(dia));
    }

    /** Algoritmo gregoriano anônimo (Meeus/Jones/Butcher). */
    private static LocalDate pascoa(int ano) {
        int a = Math.floorMod(ano, 19);
        int b = Math.floorDiv(ano, 100);
        int c = Math.floorMod(ano, 100);
        int d = Math.floorDiv(b, 4);
        int e = Math.floorMod(b, 4);
        int f = Math.floorDiv(b + 8, 25);
        int g = Math.floorDiv(b - f + 1, 3);
        int h = Math.floorMod(19 * a + b - d - g + 15, 30);
        int i = c / 4;
        int k = c % 4;
        int l = Math.floorMod(32 + 2 * e + 2 * i - h - k, 7);
        int m = (a + 11 * h + 22 * l) / 451;
        int resto = h + l - 7 * m + 114;
        return LocalDate.of(ano, resto / 31, resto % 31 + 1);
    }
}
