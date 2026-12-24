package br.com.rpx.pactumapi.adapter.out.telegram;

import br.com.rpx.pactumapi.domain.model.ResultadoEnvio;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.meta.TelegramUrl;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/** O cliente é o real, apontado para um servidor local que faz o papel do Telegram. */
@ExtendWith(OutputCaptureExtension.class)
class EnvioTelegramAdapterTest {

    private static final String TOKEN = "123456:segredo-do-bot";

    private static ResultadoEnvio enviar(int porta) {
        var url = TelegramUrl.builder().schema("http").host("127.0.0.1").port(porta).build();
        return new EnvioTelegramAdapter(new OkHttpTelegramClient(TOKEN, url)).enviar(42L, "olá");
    }

    private static ResultadoEnvio enviarComResposta(int status, String corpo) throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", exchange -> {
            byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        servidor.start();
        try {
            return enviar(servidor.getAddress().getPort());
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void deve_informar_envio_quando_o_telegram_aceita() throws IOException {
        assertThat(enviarComResposta(200,
                "{\"ok\":true,\"result\":{\"message_id\":1,\"date\":0,\"chat\":{\"id\":42,\"type\":\"private\"}}}"))
                .isEqualTo(ResultadoEnvio.ENVIADO);
    }

    @Test
    void deve_informar_chat_bloqueado() throws IOException {
        assertThat(enviarComResposta(403,
                "{\"ok\":false,\"error_code\":403,\"description\":\"Forbidden: bot was blocked by the user\"}"))
                .isEqualTo(ResultadoEnvio.CHAT_BLOQUEADO);
    }

    @Test
    void outra_recusa_deve_ser_falha_sem_token_no_log(CapturedOutput saida) throws IOException {
        assertThat(enviarComResposta(500, "{\"ok\":false,\"error_code\":500,\"description\":\"erro\"}"))
                .isEqualTo(ResultadoEnvio.FALHA);
        assertThat(enviarComResposta(502, "<html>fora do ar</html>")).isEqualTo(ResultadoEnvio.FALHA);
        assertThat(saida.getAll()).contains("500").doesNotContain("segredo-do-bot");
    }

    @Test
    void falha_de_conexao_nao_deve_expor_o_token(CapturedOutput saida) {
        assertThat(enviar(1)).isEqualTo(ResultadoEnvio.FALHA);
        assertThat(saida.getAll()).contains("Falha ao enviar").doesNotContain("segredo-do-bot");
    }
}
