package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.config.UseCase;
import br.com.rpx.pactumapi.domain.exception.TelegramIndisponivelException;
import br.com.rpx.pactumapi.domain.model.CodigoTelegram;
import br.com.rpx.pactumapi.domain.model.LinkTelegram;
import br.com.rpx.pactumapi.domain.model.SituacaoTelegram;
import br.com.rpx.pactumapi.domain.model.VinculoTelegram;
import br.com.rpx.pactumapi.domain.port.in.ConectarTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.in.ConsultarVinculoTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.in.DesconectarTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.in.GerarCodigoTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.out.BotTelegramPort;
import br.com.rpx.pactumapi.domain.port.out.CodigoTelegramPort;
import br.com.rpx.pactumapi.domain.port.out.VinculoTelegramPort;
import lombok.RequiredArgsConstructor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@UseCase
@RequiredArgsConstructor
public class VinculoTelegramService implements GerarCodigoTelegramUseCase, ConectarTelegramUseCase,
        ConsultarVinculoTelegramUseCase, DesconectarTelegramUseCase {

    static final Duration VALIDADE_DO_CODIGO = Duration.ofMinutes(10);
    /** Em base64url viram 43 caracteres; o parâmetro start do Telegram aceita até 64. */
    private static final int BYTES_DO_CODIGO = 32;

    private final SecureRandom aleatorio = new SecureRandom();
    private final CodigoTelegramPort codigoPort;
    private final VinculoTelegramPort vinculoPort;
    private final BotTelegramPort botPort;
    private final Clock clock;

    @Override
    public LinkTelegram gerar(UUID usuarioId) {
        if (!botPort.disponivel()) {
            throw new TelegramIndisponivelException();
        }
        String codigo = novoCodigo();
        Instant expiraEm = clock.instant().plus(VALIDADE_DO_CODIGO);
        codigoPort.salvar(new CodigoTelegram(usuarioId, hash(codigo), expiraEm));
        return new LinkTelegram(botPort.linkDeConexao(codigo), expiraEm);
    }

    @Override
    public boolean conectar(String codigo, long chatId) {
        Instant agora = clock.instant();
        return codigoPort.consumir(hash(codigo), agora)
                .map(usuarioId -> {
                    vinculoPort.substituir(new VinculoTelegram(usuarioId, chatId, agora, null));
                    return true;
                })
                .orElse(false);
    }

    @Override
    public SituacaoTelegram consultar(UUID usuarioId) {
        boolean disponivel = botPort.disponivel();
        return vinculoPort.buscarPorUsuario(usuarioId)
                .map(vinculo -> new SituacaoTelegram(disponivel, true, vinculo.conectadoEm()))
                .orElseGet(() -> new SituacaoTelegram(disponivel, false, null));
    }

    @Override
    public void desconectar(UUID usuarioId) {
        codigoPort.removerDoUsuario(usuarioId);
        vinculoPort.remover(usuarioId);
    }

    private String novoCodigo() {
        byte[] bytes = new byte[BYTES_DO_CODIGO];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String codigo) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha256.digest(codigo.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }
}
