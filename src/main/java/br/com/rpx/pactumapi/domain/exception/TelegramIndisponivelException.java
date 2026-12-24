package br.com.rpx.pactumapi.domain.exception;

public class TelegramIndisponivelException extends RuntimeException {
    public TelegramIndisponivelException() {
        super("A integração com o Telegram está indisponível");
    }
}
