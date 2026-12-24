package br.com.rpx.pactumapi.domain.exception;

public class LancamentoDuplicadoException extends RuntimeException {
    public LancamentoDuplicadoException() {
        super("Já existe um lançamento desta conta recorrente nesse mês");
    }
}
