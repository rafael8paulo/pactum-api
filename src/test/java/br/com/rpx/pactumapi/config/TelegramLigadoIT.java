package br.com.rpx.pactumapi.config;

import br.com.rpx.pactumapi.adapter.in.agenda.AlertasDeMetaAgendador;
import br.com.rpx.pactumapi.adapter.in.telegram.RegistroDoBot;
import br.com.rpx.pactumapi.adapter.in.telegram.TelegramBot;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/** Com token, o bot e o agendamento existem. O long polling é substituído para não usar a rede. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:telegramligadoit;DB_CLOSE_DELAY=-1",
        "pactum.telegram.token=123456:token-de-teste"
})
class TelegramLigadoIT {

    @Autowired ApplicationContext context;
    @MockitoBean TelegramBotsLongPollingApplication longPolling;

    @Test
    void deve_registrar_o_bot_e_agendar_os_alertas() throws Exception {
        assertThat(context.getBeansOfType(RegistroDoBot.class)).hasSize(1);
        assertThat(context.getBeansOfType(AlertasDeMetaAgendador.class)).hasSize(1);
        verify(longPolling, timeout(5000)).registerBot(eq("123456:token-de-teste"), eq(context.getBean(TelegramBot.class)));
    }
}
