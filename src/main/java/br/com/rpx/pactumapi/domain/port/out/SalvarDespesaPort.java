package br.com.rpx.pactumapi.domain.port.out;

import br.com.rpx.pactumapi.domain.model.Despesa;

import java.util.List;

public interface SalvarDespesaPort {
    Despesa salvar(Despesa despesa);
    /** Grava todas ou nenhuma. */
    List<Despesa> salvarTodas(List<Despesa> despesas);
}
