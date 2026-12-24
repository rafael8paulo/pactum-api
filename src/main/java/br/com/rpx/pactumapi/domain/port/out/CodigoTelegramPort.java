package br.com.rpx.pactumapi.domain.port.out;

import br.com.rpx.pactumapi.domain.model.CodigoTelegram;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface CodigoTelegramPort {
    /** Substitui o código anterior do mesmo usuário. */
    void salvar(CodigoTelegram codigo);

    /** Apaga o código válido e devolve o dono. Atômico: só um chamador o consome. */
    Optional<UUID> consumir(String hash, Instant agora);

    void removerDoUsuario(UUID usuarioId);
}
