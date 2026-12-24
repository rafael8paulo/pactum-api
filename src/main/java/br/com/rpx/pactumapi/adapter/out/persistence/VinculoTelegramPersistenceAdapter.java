package br.com.rpx.pactumapi.adapter.out.persistence;

import br.com.rpx.pactumapi.adapter.out.persistence.entity.TelegramVinculoJpaEntity;
import br.com.rpx.pactumapi.adapter.out.persistence.repository.TelegramVinculoJpaRepository;
import br.com.rpx.pactumapi.domain.model.VinculoTelegram;
import br.com.rpx.pactumapi.domain.port.out.VinculoTelegramPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class VinculoTelegramPersistenceAdapter implements VinculoTelegramPort {

    private final TelegramVinculoJpaRepository repository;

    @Override
    public void substituir(VinculoTelegram vinculo) {
        repository.apagarDoUsuarioOuDoChat(vinculo.usuarioId(), vinculo.chatId());
        repository.save(new TelegramVinculoJpaEntity(vinculo.usuarioId(), vinculo.chatId(),
                vinculo.conectadoEm(), vinculo.ultimaVerificacao()));
    }

    @Override
    public Optional<VinculoTelegram> buscarPorUsuario(UUID usuarioId) {
        return repository.findById(usuarioId).map(VinculoTelegramPersistenceAdapter::toDomain);
    }

    @Override
    public List<VinculoTelegram> listarSemVerificacaoDesde(LocalDate dia) {
        return repository.semVerificacaoDesde(dia).stream()
                .map(VinculoTelegramPersistenceAdapter::toDomain)
                .toList();
    }

    @Override
    public void registrarVerificacao(UUID usuarioId, LocalDate dia) {
        repository.registrarVerificacao(usuarioId, dia);
    }

    @Override
    public void remover(UUID usuarioId) {
        repository.apagarDoUsuario(usuarioId);
    }

    private static VinculoTelegram toDomain(TelegramVinculoJpaEntity entity) {
        return new VinculoTelegram(entity.getUsuarioId(), entity.getChatId(),
                entity.getConectadoEm(), entity.getUltimaVerificacao());
    }
}
