package br.com.rpx.pactumapi.domain.port.out;

import br.com.rpx.pactumapi.domain.model.ResultadoEnvio;

public interface EnviarMensagemPort {
    ResultadoEnvio enviar(long chatId, String texto);
}
