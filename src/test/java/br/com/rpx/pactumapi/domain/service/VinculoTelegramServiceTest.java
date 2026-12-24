package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.domain.exception.TelegramIndisponivelException;
import br.com.rpx.pactumapi.domain.model.CodigoTelegram;
import br.com.rpx.pactumapi.domain.model.LinkTelegram;
import br.com.rpx.pactumapi.domain.model.VinculoTelegram;
import br.com.rpx.pactumapi.domain.port.out.BotTelegramPort;
import br.com.rpx.pactumapi.domain.port.out.CodigoTelegramPort;
import br.com.rpx.pactumapi.domain.port.out.VinculoTelegramPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VinculoTelegramServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-10T12:00:00Z");

    @Mock VinculoTelegramPort vinculoPort;
    @Mock BotTelegramPort botPort;

    private final CodigosEmMemoria codigos = new CodigosEmMemoria();
    private final UUID usuarioId = UUID.randomUUID();
    private Instant agora = AGORA;
    private VinculoTelegramService service;

    @BeforeEach
    void preparar() {
        Clock clock = new Clock() {
            @Override public ZoneId getZone() { return ZoneId.of("America/Sao_Paulo"); }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { return agora; }
        };
        service = new VinculoTelegramService(codigos, vinculoPort, botPort, clock);
        lenient().when(botPort.disponivel()).thenReturn(true);
        lenient().when(botPort.linkDeConexao(anyString())).thenAnswer(i -> "link:" + i.getArgument(0));
    }

    private String gerarCodigo() {
        return service.gerar(usuarioId).url().substring("link:".length());
    }

    @Test
    void deve_gerar_link_com_codigo_aleatorio_valido_por_10_minutos() {
        LinkTelegram link = service.gerar(usuarioId);

        assertThat(link.url()).matches("link:[A-Za-z0-9_-]{43}");
        assertThat(link.expiraEm()).isEqualTo(AGORA.plus(Duration.ofMinutes(10)));
        assertThat(codigos.porUsuario.get(usuarioId).hash()).hasSize(64).doesNotContain(link.url().substring(5));
    }

    @Test
    void deve_conectar_o_chat_com_codigo_valido() {
        assertThat(service.conectar(gerarCodigo(), 42L)).isTrue();

        ArgumentCaptor<VinculoTelegram> vinculo = ArgumentCaptor.forClass(VinculoTelegram.class);
        verify(vinculoPort).substituir(vinculo.capture());
        assertThat(vinculo.getValue()).isEqualTo(new VinculoTelegram(usuarioId, 42L, AGORA, null));
    }

    @Test
    void nao_deve_conectar_quando_o_codigo_expirou() {
        String codigo = gerarCodigo();
        agora = AGORA.plus(Duration.ofMinutes(10));

        assertThat(service.conectar(codigo, 42L)).isFalse();
        verify(vinculoPort, never()).substituir(any());
    }

    @Test
    void deve_aceitar_o_codigo_uma_unica_vez() {
        String codigo = gerarCodigo();
        service.conectar(codigo, 42L);

        assertThat(service.conectar(codigo, 43L)).isFalse();
    }

    @Test
    void codigo_novo_deve_invalidar_o_anterior() {
        String antigo = gerarCodigo();
        String novo = gerarCodigo();

        assertThat(service.conectar(antigo, 42L)).isFalse();
        assertThat(service.conectar(novo, 42L)).isTrue();
    }

    @Test
    void nao_deve_gerar_codigo_quando_nao_ha_bot() {
        when(botPort.disponivel()).thenReturn(false);

        assertThatThrownBy(() -> service.gerar(usuarioId)).isInstanceOf(TelegramIndisponivelException.class);
        assertThat(codigos.porUsuario).isEmpty();
    }

    @Test
    void deve_informar_a_situacao_do_vinculo() {
        when(vinculoPort.buscarPorUsuario(usuarioId))
                .thenReturn(Optional.of(new VinculoTelegram(usuarioId, 42L, AGORA, null)));

        assertThat(service.consultar(usuarioId).conectado()).isTrue();
        assertThat(service.consultar(usuarioId).conectadoEm()).isEqualTo(AGORA);
        assertThat(service.consultar(UUID.randomUUID()).conectado()).isFalse();
    }

    @Test
    void desconectar_deve_remover_vinculo_e_codigo_pendente() {
        String codigo = gerarCodigo();

        service.desconectar(usuarioId);

        verify(vinculoPort).remover(usuarioId);
        assertThat(service.conectar(codigo, 42L)).isFalse();
    }

    private static class CodigosEmMemoria implements CodigoTelegramPort {
        private final Map<UUID, CodigoTelegram> porUsuario = new HashMap<>();

        @Override
        public void salvar(CodigoTelegram codigo) {
            porUsuario.put(codigo.usuarioId(), codigo);
        }

        @Override
        public Optional<UUID> consumir(String hash, Instant agora) {
            Optional<UUID> dono = porUsuario.values().stream()
                    .filter(c -> c.hash().equals(hash) && c.expiraEm().isAfter(agora))
                    .map(CodigoTelegram::usuarioId)
                    .findFirst();
            dono.ifPresent(porUsuario::remove);
            return dono;
        }

        @Override
        public void removerDoUsuario(UUID usuarioId) {
            porUsuario.remove(usuarioId);
        }
    }
}
