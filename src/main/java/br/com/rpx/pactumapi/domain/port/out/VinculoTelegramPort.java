package br.com.rpx.pactumapi.domain.port.out;

import br.com.rpx.pactumapi.domain.model.VinculoTelegram;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VinculoTelegramPort {
    /** Remove antes qualquer vínculo do mesmo usuário ou do mesmo chat. */
    void substituir(VinculoTelegram vinculo);

    Optional<VinculoTelegram> buscarPorUsuario(UUID usuarioId);

    List<VinculoTelegram> listarSemVerificacaoDesde(LocalDate dia);

    void registrarVerificacao(UUID usuarioId, LocalDate dia);

    void remover(UUID usuarioId);
}
