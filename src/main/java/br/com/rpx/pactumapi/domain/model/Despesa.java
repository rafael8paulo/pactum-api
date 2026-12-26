package br.com.rpx.pactumapi.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * @param dataVencimento       nula só na entrada dos casos de uso, quando o cliente não informa a data
 * @param vencimentoAutomatico verdadeiro quando a data é a do sistema, e não uma escolhida pelo usuário
 */
public record Despesa(
        UUID id,
        String descricao,
        BigDecimal valor,
        StatusDespesa status,
        YearMonth competencia,
        CategoriaDespesa categoria,
        UUID usuarioId,
        UUID contaRecorrenteId,
        LocalDate dataVencimento,
        boolean vencimentoAutomatico
) {
    public boolean vencida(LocalDate hoje) {
        return status == StatusDespesa.PENDENTE && dataVencimento.isBefore(hoje);
    }
}
