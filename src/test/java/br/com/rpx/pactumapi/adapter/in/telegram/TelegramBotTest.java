package br.com.rpx.pactumapi.adapter.in.telegram;

import br.com.rpx.pactumapi.domain.port.in.ConectarTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.out.EnviarMensagemPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.chat.Chat;
import org.telegram.telegrambots.meta.api.objects.message.Message;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TelegramBotTest {

    @Mock ConectarTelegramUseCase conectarUseCase;
    @Mock EnviarMensagemPort enviarPort;

    private void receber(String texto, String tipoDeChat) {
        TelegramBot bot = new TelegramBot(conectarUseCase, enviarPort);
        Message message = new Message();
        message.setChat(Chat.builder().id(42L).type(tipoDeChat).build());
        message.setText(texto);
        Update update = new Update();
        update.setMessage(message);
        bot.consume(update);
    }

    @Test
    void codigo_valido_deve_conectar_e_confirmar() {
        when(conectarUseCase.conectar("abc", 42L)).thenReturn(true);

        receber("/start abc", "private");

        verify(enviarPort).enviar(42L, TelegramBot.CONECTADO);
    }

    @Test
    void codigo_que_nao_vale_deve_orientar_a_gerar_outro() {
        receber("/start velho", "private");

        verify(enviarPort).enviar(42L, TelegramBot.LINK_INVALIDO);
    }

    @Test
    void codigo_enviado_em_grupo_nao_deve_conectar() {
        receber("/start abc", "group");

        verifyNoInteractions(conectarUseCase);
        verify(enviarPort).enviar(42L, TelegramBot.COMO_CONECTAR);
    }

    @Test
    void mensagem_qualquer_deve_receber_somente_a_orientacao() {
        receber("quanto eu gastei?", "private");

        verifyNoInteractions(conectarUseCase);
        verify(enviarPort).enviar(42L, TelegramBot.COMO_CONECTAR);
    }

    @Test
    void start_sem_codigo_deve_receber_a_orientacao() {
        receber("/start", "private");

        verifyNoInteractions(conectarUseCase);
        verify(enviarPort).enviar(42L, TelegramBot.COMO_CONECTAR);
    }

    @Test
    void falha_ao_conectar_nao_deve_estourar() {
        when(conectarUseCase.conectar(any(), anyLong())).thenThrow(new IllegalStateException("banco"));

        receber("/start abc", "private");

        verify(enviarPort).enviar(42L, TelegramBot.LINK_INVALIDO);
    }

    @Test
    void atualizacao_sem_mensagem_deve_ser_ignorada() {
        new TelegramBot(conectarUseCase, enviarPort).consume(new Update());

        verifyNoInteractions(conectarUseCase, enviarPort);
    }
}
