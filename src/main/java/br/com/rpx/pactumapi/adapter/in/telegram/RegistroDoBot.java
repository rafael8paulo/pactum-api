package br.com.rpx.pactumapi.adapter.in.telegram;

import br.com.rpx.pactumapi.config.telegram.ConditionalOnTelegram;
import br.com.rpx.pactumapi.config.telegram.TelegramProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

/**
 * Liga o long polling depois que a API subiu: registrar o bot chama o Telegram, e uma falha dele
 * (rede, token inválido) não pode impedir a API de iniciar. Tenta de novo até conseguir.
 */
@Slf4j
@Component
@ConditionalOnTelegram
@RequiredArgsConstructor
public class RegistroDoBot {

    private final TelegramBotsLongPollingApplication longPolling;
    private final TelegramBot bot;
    private final TelegramProperties properties;
    private boolean registrado;

    @Scheduled(fixedDelayString = "PT1M")
    public void registrar() {
        if (registrado) {
            return;
        }
        try {
            longPolling.registerBot(properties.getToken(), bot);
            registrado = true;
            log.info("Bot do Telegram conectado");
        } catch (TelegramApiException | RuntimeException e) {
            // só o tipo da falha: a mensagem pode trazer a URL, que contém o token
            log.warn("Não foi possível conectar o bot ao Telegram; nova tentativa em 1 minuto ({})",
                    e.getClass().getSimpleName());
            descartar();
        }
    }

    /** A biblioteca guarda a sessão mesmo quando falha; sem descartar, recusa o novo registro. */
    private void descartar() {
        try {
            longPolling.unregisterBot(properties.getToken());
        } catch (TelegramApiException e) {
            log.debug("Não havia sessão do bot a descartar");
        }
    }
}
