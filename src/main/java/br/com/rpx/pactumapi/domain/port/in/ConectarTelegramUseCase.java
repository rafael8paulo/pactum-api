package br.com.rpx.pactumapi.domain.port.in;

public interface ConectarTelegramUseCase {
    /** Falso quando o código não existe, já foi usado ou expirou. */
    boolean conectar(String codigo, long chatId);
}
