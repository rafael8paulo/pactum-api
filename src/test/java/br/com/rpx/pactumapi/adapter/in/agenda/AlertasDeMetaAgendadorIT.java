package br.com.rpx.pactumapi.adapter.in.agenda;

import br.com.rpx.pactumapi.domain.model.MetaEconomia;
import br.com.rpx.pactumapi.domain.model.Receita;
import br.com.rpx.pactumapi.domain.model.CategoriaReceita;
import br.com.rpx.pactumapi.domain.model.ResultadoEnvio;
import br.com.rpx.pactumapi.domain.model.VinculoTelegram;
import br.com.rpx.pactumapi.domain.port.in.ConsultarAlertasDevidosUseCase;
import br.com.rpx.pactumapi.domain.port.in.ConsultarVinculoTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.in.DesconectarTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.in.RegistrarAlertasUseCase;
import br.com.rpx.pactumapi.domain.port.out.EnviarMensagemPort;
import br.com.rpx.pactumapi.domain.port.out.SalvarMetaEconomiaPort;
import br.com.rpx.pactumapi.domain.port.out.SalvarReceitaPort;
import br.com.rpx.pactumapi.domain.port.out.VinculoTelegramPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Casos de uso e banco reais; só o envio ao Telegram é substituído. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:agendait;DB_CLOSE_DELAY=-1")
class AlertasDeMetaAgendadorIT {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Instant DIA_10 = Instant.parse("2026-12-10T14:00:00Z");
    private static Instant agora = DIA_10;

    @TestConfiguration
    static class RelogioDeTeste {
        @Bean
        @Primary
        Clock relogio() {
            return new Clock() {
                @Override public ZoneId getZone() { return FUSO; }
                @Override public Clock withZone(ZoneId zone) { return this; }
                @Override public Instant instant() { return agora; }
            };
        }
    }

    @Autowired ConsultarAlertasDevidosUseCase consultar;
    @Autowired RegistrarAlertasUseCase registrar;
    @Autowired DesconectarTelegramUseCase desconectar;
    @Autowired ConsultarVinculoTelegramUseCase vinculo;
    @Autowired VinculoTelegramPort vinculos;
    @Autowired SalvarMetaEconomiaPort salvarMeta;
    @Autowired SalvarReceitaPort salvarReceita;
    @Autowired PlatformTransactionManager transactionManager;

    private final List<Long> tentativas = new ArrayList<>();
    private final Map<Long, ResultadoEnvio> respostas = new HashMap<>();
    private final EnviarMensagemPort envio = (chatId, texto) -> {
        tentativas.add(chatId);
        return respostas.getOrDefault(chatId, ResultadoEnvio.ENVIADO);
    };

    private AlertasDeMetaAgendador agendador;

    @BeforeEach
    void preparar() {
        agora = DIA_10;
        // tira da fila o que outros testes deixaram
        consultar.pendentesDeVerificacao().forEach(v -> desconectar.desconectar(v.usuarioId()));
        agendador = new AlertasDeMetaAgendador(consultar, registrar, desconectar, envio);
    }

    /** Usuário com meta de 1000 e receita de 800 em dezembro: deve um alerta de saldo abaixo. */
    private UUID usuarioAbaixoDaMeta(long chatId) {
        UUID usuario = UUID.randomUUID();
        YearMonth dezembro = YearMonth.of(2026, 12);
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            vinculos.substituir(new VinculoTelegram(usuario, chatId, DIA_10.minusSeconds(3600), null));
            salvarMeta.salvar(new MetaEconomia(null, dezembro, new BigDecimal("1000.00"), usuario));
            salvarReceita.salvar(new Receita(null, "Salário", new BigDecimal("800.00"), dezembro,
                    CategoriaReceita.values()[0], usuario));
        });
        return usuario;
    }

    private void proximaExecucao(long segundos) {
        agora = agora.plusSeconds(segundos);
        agendador.verificar();
    }

    @Test
    void deve_verificar_uma_vez_por_dia_sem_repetir_o_alerta() {
        usuarioAbaixoDaMeta(1L);

        agendador.verificar();
        proximaExecucao(3600);
        assertThat(tentativas).containsExactly(1L);

        proximaExecucao(86_400);
        assertThat(tentativas).containsExactly(1L);
        assertThat(consultar.pendentesDeVerificacao()).isEmpty();
    }

    @Test
    void deve_tentar_de_novo_na_execucao_seguinte_quando_o_envio_falha() {
        usuarioAbaixoDaMeta(2L);
        respostas.put(2L, ResultadoEnvio.FALHA);
        agendador.verificar();

        respostas.clear();
        proximaExecucao(3600);
        proximaExecucao(3600);

        assertThat(tentativas).containsExactly(2L, 2L);
    }

    @Test
    void falha_de_um_usuario_nao_deve_impedir_os_demais() {
        usuarioAbaixoDaMeta(3L);
        usuarioAbaixoDaMeta(4L);
        List<Long> entregues = new ArrayList<>();
        var comErro = new AlertasDeMetaAgendador(consultar, registrar, desconectar, (chatId, texto) -> {
            if (chatId == 3L) throw new IllegalStateException("erro inesperado");
            entregues.add(chatId);
            return ResultadoEnvio.ENVIADO;
        });

        comErro.verificar();

        assertThat(entregues).containsExactly(4L);
    }

    @Test
    void bot_bloqueado_deve_remover_o_vinculo() {
        UUID usuario = usuarioAbaixoDaMeta(5L);
        respostas.put(5L, ResultadoEnvio.CHAT_BLOQUEADO);

        agendador.verificar();

        assertThat(vinculo.consultar(usuario).conectado()).isFalse();
    }

    @Test
    void quem_desconecta_nao_recebe_mais_alertas() {
        UUID usuario = usuarioAbaixoDaMeta(6L);
        desconectar.desconectar(usuario);

        agendador.verificar();

        assertThat(tentativas).isEmpty();
    }
}
