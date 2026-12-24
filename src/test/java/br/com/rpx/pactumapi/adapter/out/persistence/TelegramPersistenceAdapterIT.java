package br.com.rpx.pactumapi.adapter.out.persistence;

import br.com.rpx.pactumapi.domain.model.CodigoTelegram;
import br.com.rpx.pactumapi.domain.model.RegistroAlerta;
import br.com.rpx.pactumapi.domain.model.SituacaoAlerta;
import br.com.rpx.pactumapi.domain.model.VinculoTelegram;
import br.com.rpx.pactumapi.domain.port.out.CodigoTelegramPort;
import br.com.rpx.pactumapi.domain.port.out.RegistroAlertaPort;
import br.com.rpx.pactumapi.domain.port.out.VinculoTelegramPort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Sem transação de teste: o consumo concorrente precisa de transações que de fato gravem. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:telegramit;DB_CLOSE_DELAY=-1")
class TelegramPersistenceAdapterIT {

    private static final Instant AGORA = Instant.parse("2026-12-10T12:00:00Z");

    @Autowired CodigoTelegramPort codigos;
    @Autowired VinculoTelegramPort vinculos;
    @Autowired RegistroAlertaPort registros;
    @Autowired PlatformTransactionManager transactionManager;

    private <T> T emTransacao(java.util.function.Supplier<T> acao) {
        return new TransactionTemplate(transactionManager).execute(status -> acao.get());
    }

    private void emTransacao(Runnable acao) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> acao.run());
    }

    private Optional<UUID> consumir(String hash, Instant quando) {
        return emTransacao(() -> codigos.consumir(hash, quando));
    }

    @Test
    void codigo_deve_ser_consumido_uma_unica_vez_mesmo_em_paralelo() {
        UUID usuario = UUID.randomUUID();
        emTransacao(() -> codigos.salvar(new CodigoTelegram(usuario, "paralelo", AGORA.plusSeconds(600))));

        List<CompletableFuture<Optional<UUID>>> tentativas = IntStream.range(0, 8)
                .mapToObj(i -> CompletableFuture.supplyAsync(() -> consumir("paralelo", AGORA)))
                .toList();

        assertThat(tentativas.stream().map(CompletableFuture::join).flatMap(Optional::stream))
                .containsExactly(usuario);
    }

    @Test
    void codigo_expirado_nao_deve_ser_consumido() {
        UUID usuario = UUID.randomUUID();
        emTransacao(() -> codigos.salvar(new CodigoTelegram(usuario, "expirado", AGORA)));

        assertThat(consumir("expirado", AGORA)).isEmpty();
    }

    @Test
    void codigo_novo_deve_substituir_o_do_mesmo_usuario() {
        UUID usuario = UUID.randomUUID();
        emTransacao(() -> codigos.salvar(new CodigoTelegram(usuario, "antigo", AGORA.plusSeconds(600))));
        emTransacao(() -> codigos.salvar(new CodigoTelegram(usuario, "novo", AGORA.plusSeconds(600))));

        assertThat(consumir("antigo", AGORA)).isEmpty();
        assertThat(consumir("novo", AGORA)).contains(usuario);
    }

    @Test
    void cada_usuario_tem_um_chat_e_cada_chat_um_usuario() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        emTransacao(() -> vinculos.substituir(new VinculoTelegram(a, 1L, AGORA, null)));
        emTransacao(() -> vinculos.substituir(new VinculoTelegram(a, 2L, AGORA, null)));
        assertThat(emTransacao(() -> vinculos.buscarPorUsuario(a)).orElseThrow().chatId()).isEqualTo(2L);

        emTransacao(() -> vinculos.substituir(new VinculoTelegram(b, 2L, AGORA, null)));
        assertThat(emTransacao(() -> vinculos.buscarPorUsuario(a))).isEmpty();
        assertThat(emTransacao(() -> vinculos.buscarPorUsuario(b))).isPresent();
    }

    @Test
    void deve_listar_apenas_quem_nao_foi_verificado_no_dia() {
        UUID usuario = UUID.randomUUID();
        LocalDate hoje = LocalDate.of(2026, 12, 10);
        emTransacao(() -> vinculos.substituir(new VinculoTelegram(usuario, 77L, AGORA, null)));

        assertThat(emTransacao(() -> vinculos.listarSemVerificacaoDesde(hoje)))
                .extracting(VinculoTelegram::usuarioId).contains(usuario);
        emTransacao(() -> vinculos.registrarVerificacao(usuario, hoje));
        assertThat(emTransacao(() -> vinculos.listarSemVerificacaoDesde(hoje)))
                .extracting(VinculoTelegram::usuarioId).doesNotContain(usuario);
        assertThat(emTransacao(() -> vinculos.listarSemVerificacaoDesde(hoje.plusDays(1))))
                .extracting(VinculoTelegram::usuarioId).contains(usuario);
    }

    @Test
    void registro_de_alerta_deve_ser_atualizado_na_mesma_linha() {
        UUID usuario = UUID.randomUUID();
        YearMonth mes = YearMonth.of(2026, 12);
        var abaixo = RegistroAlerta.vazio(usuario, mes).comSituacao(SituacaoAlerta.ABAIXO);
        emTransacao(() -> registros.salvar(abaixo));
        emTransacao(() -> registros.salvar(abaixo.comFechamentoEnviado(AGORA)));

        assertThat(emTransacao(() -> registros.buscar(usuario, mes))).contains(abaixo.comFechamentoEnviado(AGORA));
    }
}
