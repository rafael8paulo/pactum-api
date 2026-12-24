package br.com.rpx.pactumapi.adapter.out.telegram;

import br.com.rpx.pactumapi.config.telegram.ConditionalOnTelegram;
import br.com.rpx.pactumapi.domain.model.ResultadoEnvio;
import br.com.rpx.pactumapi.domain.port.out.EnviarMensagemPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

/**
 * O token faz parte da URL da API do Telegram: nenhuma mensagem de exceção da biblioteca vai para
 * o log, só o código de erro ou o tipo da causa.
 */
@Slf4j
@Component
@ConditionalOnTelegram
@RequiredArgsConstructor
public class EnvioTelegramAdapter implements EnviarMensagemPort {

    private static final int PROIBIDO = 403;

    private final TelegramClient client;

    @Override
    public ResultadoEnvio enviar(long chatId, String texto) {
        try {
            client.execute(SendMessage.builder().chatId(chatId).text(texto).build());
            return ResultadoEnvio.ENVIADO;
        } catch (TelegramApiRequestException e) {
            if (Integer.valueOf(PROIBIDO).equals(e.getErrorCode())) {
                return ResultadoEnvio.CHAT_BLOQUEADO;
            }
            log.warn("O Telegram recusou a mensagem: código {}", e.getErrorCode());
            return ResultadoEnvio.FALHA;
        } catch (TelegramApiException | RuntimeException e) {
            Throwable causa = e.getCause() != null ? e.getCause() : e;
            log.warn("Falha ao enviar mensagem ao Telegram: {}", causa.getClass().getSimpleName());
            return ResultadoEnvio.FALHA;
        }
    }
}
