package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.domain.model.ContaRecorrente;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import br.com.rpx.pactumapi.domain.model.VencimentoPadrao;

import java.time.YearMonth;

class GeradorDespesaRecorrente {

    private GeradorDespesaRecorrente() {}

    static Despesa gerar(ContaRecorrente conta, YearMonth competencia) {
        return new Despesa(null, conta.descricao(), conta.valorPadrao(), StatusDespesa.PENDENTE,
                competencia, conta.categoria(), conta.usuarioId(), conta.id(),
                VencimentoPadrao.para(conta, competencia), true);
    }
}
