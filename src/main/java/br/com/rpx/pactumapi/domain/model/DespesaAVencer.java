package br.com.rpx.pactumapi.domain.model;

public record DespesaAVencer(Despesa despesa, MomentoVencimento momento) {

    public AvisoVencimento aviso() {
        return new AvisoVencimento(despesa.id(), despesa.dataVencimento(), momento);
    }
}
