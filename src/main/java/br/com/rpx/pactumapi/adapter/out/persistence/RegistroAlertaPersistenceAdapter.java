package br.com.rpx.pactumapi.adapter.out.persistence;

import br.com.rpx.pactumapi.adapter.out.persistence.entity.TelegramAlertaJpaEntity;
import br.com.rpx.pactumapi.adapter.out.persistence.repository.TelegramAlertaJpaRepository;
import br.com.rpx.pactumapi.domain.model.RegistroAlerta;
import br.com.rpx.pactumapi.domain.port.out.RegistroAlertaPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.YearMonth;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class RegistroAlertaPersistenceAdapter implements RegistroAlertaPort {

    private final TelegramAlertaJpaRepository repository;

    @Override
    public Optional<RegistroAlerta> buscar(UUID usuarioId, YearMonth competencia) {
        return repository.findById(new TelegramAlertaJpaEntity.Chave(usuarioId, competencia.atDay(1)))
                .map(entity -> new RegistroAlerta(entity.getUsuarioId(), YearMonth.from(entity.getCompetencia()),
                        entity.getSituacao(), entity.getFechamentoEnviadoEm()));
    }

    @Override
    public void salvar(RegistroAlerta registro) {
        repository.save(new TelegramAlertaJpaEntity(registro.usuarioId(), registro.competencia().atDay(1),
                registro.situacao(), registro.fechamentoEnviadoEm()));
    }
}
