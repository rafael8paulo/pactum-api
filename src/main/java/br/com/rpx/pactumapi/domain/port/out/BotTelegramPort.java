package br.com.rpx.pactumapi.domain.port.out;

public interface BotTelegramPort {
    boolean disponivel();

    String linkDeConexao(String codigo);
}
