package br.com.rpx.pactumapi.adapter.in.telegram;

import br.com.rpx.pactumapi.config.telegram.ConditionalOnTelegram;
import br.com.rpx.pactumapi.domain.port.in.ConectarTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.out.EnviarMensagemPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.longpolling.interfaces.LongPollingUpdateConsumer;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.message.Message;

import java.util.List;

@Slf4j
@Component
@ConditionalOnTelegram
@RequiredArgsConstructor
public class TelegramBot implements LongPollingUpdateConsumer {

    static final String CONECTADO = "Pronto! Este chat está conectado ao Pactum. "
            + "Você vai receber aqui os avisos sobre a sua meta de economia.";
    static final String LINK_INVALIDO = "Este link não vale mais. "
            + "Gere outro no site do Pactum, em Mais > Telegram.";
    static final String COMO_CONECTAR = "Para receber os avisos do Pactum, abra o site, "
            + "entre em Mais > Telegram e toque em Conectar. A conexão é feita em conversa privada.";

    private static final String COMANDO_INICIAL = "/start ";

    private final ConectarTelegramUseCase conectarUseCase;
    private final EnviarMensagemPort enviarMensagemPort;

    @Override
    public void consume(List<Update> updates) {
        updates.forEach(this::consume);
    }

    void consume(Update update) {
        if (!update.hasMessage()) {
            return;
        }
        Message message = update.getMessage();
        boolean privado = message.getChat().isUserChat();
        // em grupo, só responde a texto: entradas e saídas de membros também chegam como mensagem
        if (!privado && !message.hasText()) {
            return;
        }
        enviarMensagemPort.enviar(message.getChatId(), responder(message, privado));
    }

    private String responder(Message message, boolean privado) {
        String texto = message.hasText() ? message.getText() : "";
        if (!privado || !texto.startsWith(COMANDO_INICIAL)) {
            return COMO_CONECTAR;
        }
        String codigo = texto.substring(COMANDO_INICIAL.length()).trim();
        try {
            return conectarUseCase.conectar(codigo, message.getChatId()) ? CONECTADO : LINK_INVALIDO;
        } catch (RuntimeException e) {
            log.error("Falha ao conectar um chat do Telegram", e);
            return LINK_INVALIDO;
        }
    }
}
