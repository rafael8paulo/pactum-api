package br.com.rpx.pactumapi.adapter.in.telegram;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.longpolling.util.DefaultGetUpdatesGenerator;
import org.telegram.telegrambots.meta.TelegramUrl;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** O token faz parte da URL: confere que a biblioteca não o escreve no log quando o polling falha. */
@ExtendWith(OutputCaptureExtension.class)
class LongPollingLogTest {

    private static final String TOKEN = "123456:segredo-do-bot";

    @Test
    void erros_do_long_polling_nao_devem_expor_o_token(CapturedOutput saida) throws Exception {
        CountDownLatch consultas = new CountDownLatch(2);
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", exchange -> {
            boolean webhook = exchange.getRequestURI().getPath().toLowerCase().contains("deletewebhook");
            byte[] corpo = (webhook ? "{\"ok\":true,\"result\":true}"
                    : "{\"ok\":false,\"error_code\":409,\"description\":\"Conflict\"}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(webhook ? 200 : 409, corpo.length);
            exchange.getResponseBody().write(corpo);
            exchange.close();
            if (!webhook) {
                consultas.countDown();
            }
        });
        servidor.start();
        var url = TelegramUrl.builder().schema("http").host("127.0.0.1")
                .port(servidor.getAddress().getPort()).build();

        try (var longPolling = new TelegramBotsLongPollingApplication()) {
            longPolling.registerBot(TOKEN, () -> url, new DefaultGetUpdatesGenerator(), updates -> {});
            assertThat(consultas.await(30, TimeUnit.SECONDS)).isTrue();
            // agora sem servidor: falha de conexão
            servidor.stop(0);
            Thread.sleep(3000);
        }

        assertThat(saida.getAll()).containsIgnoringCase("conflict").doesNotContain("segredo-do-bot");
    }
}
