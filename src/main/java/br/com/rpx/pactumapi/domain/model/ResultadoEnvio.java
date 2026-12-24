package br.com.rpx.pactumapi.domain.model;

public enum ResultadoEnvio {
    ENVIADO,
    /** O usuário bloqueou o bot: o chat não vai mais receber. */
    CHAT_BLOQUEADO,
    FALHA
}
