package br.com.rpx.pactumapi;

import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import br.com.rpx.pactumapi.domain.model.VencimentoPadrao;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;

public final class DespesasDeTeste {

    private DespesasDeTeste() {}

    /**
     * Para testes em que o vencimento não importa: data automática no 5º dia útil, sem considerar o
     * dia da conta recorrente.
     */
    public static Despesa despesa(UUID id, String descricao, BigDecimal valor, StatusDespesa status,
                                  YearMonth competencia, CategoriaDespesa categoria, UUID usuarioId,
                                  UUID contaRecorrenteId) {
        return new Despesa(id, descricao, valor, status, competencia, categoria, usuarioId, contaRecorrenteId,
                VencimentoPadrao.para(null, competencia), true);
    }
}
