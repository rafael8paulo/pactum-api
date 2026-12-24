package br.com.rpx.pactumapi.adapter.in.telegram;

import br.com.rpx.pactumapi.config.telegram.TelegramProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class RegistroDoBotTest {

    private static final String TOKEN = "123456:segredo-do-bot";

    @Mock TelegramBotsLongPollingApplication longPolling;
    @Mock TelegramBot bot;

    @Test
    void falha_no_registro_deve_ser_tentada_de_novo_sem_expor_o_token(CapturedOutput saida) throws Exception {
        when(longPolling.registerBot(TOKEN, bot))
                .thenThrow(new TelegramApiException("https://api.telegram.org/bot" + TOKEN))
                .thenReturn(null);
        RegistroDoBot registro = new RegistroDoBot(longPolling, bot, new TelegramProperties(TOKEN, "bot"));

        registro.registrar();
        registro.registrar();
        registro.registrar();

        verify(longPolling).unregisterBot(TOKEN);
        verify(longPolling, times(2)).registerBot(TOKEN, bot);
        assertThat(saida.getAll()).contains("nova tentativa").doesNotContain("segredo-do-bot");
    }
}
