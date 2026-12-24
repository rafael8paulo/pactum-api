package br.com.rpx.pactumapi.adapter.out.persistence;

import br.com.rpx.pactumapi.adapter.out.persistence.entity.TelegramCodigoJpaEntity;
import br.com.rpx.pactumapi.adapter.out.persistence.repository.TelegramCodigoJpaRepository;
import br.com.rpx.pactumapi.domain.model.CodigoTelegram;
import br.com.rpx.pactumapi.domain.port.out.CodigoTelegramPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class CodigoTelegramPersistenceAdapter implements CodigoTelegramPort {

    private final TelegramCodigoJpaRepository repository;

    @Override
    public void salvar(CodigoTelegram codigo) {
        repository.save(new TelegramCodigoJpaEntity(codigo.usuarioId(), codigo.hash(), codigo.expiraEm()));
    }

    @Override
    public Optional<UUID> consumir(String hash, Instant agora) {
        Optional<UUID> dono = repository.findByHash(hash).map(TelegramCodigoJpaEntity::getUsuarioId);
        // quem decide é o DELETE: entre dois consumos simultâneos, só um apaga a linha
        return repository.apagarValido(hash, agora) == 1 ? dono : Optional.empty();
    }

    @Override
    public void removerDoUsuario(UUID usuarioId) {
        repository.apagarDoUsuario(usuarioId);
    }
}
