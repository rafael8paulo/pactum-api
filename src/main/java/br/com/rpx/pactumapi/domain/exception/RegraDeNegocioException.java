package br.com.rpx.pactumapi.domain.exception;

/** Violação de regra de negócio: a mensagem é escrita para o usuário e vai na resposta. */
public class RegraDeNegocioException extends IllegalArgumentException {

    public RegraDeNegocioException(String mensagem) {
        super(mensagem);
    }
}
