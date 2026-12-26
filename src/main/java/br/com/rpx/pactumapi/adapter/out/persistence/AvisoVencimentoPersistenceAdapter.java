package br.com.rpx.pactumapi.adapter.out.persistence;

import br.com.rpx.pactumapi.adapter.out.persistence.entity.AlertaVencimentoJpaEntity;
import br.com.rpx.pactumapi.adapter.out.persistence.repository.AlertaVencimentoJpaRepository;
import br.com.rpx.pactumapi.domain.model.AvisoVencimento;
import br.com.rpx.pactumapi.domain.port.out.AvisoVencimentoPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
@RequiredArgsConstructor
public class AvisoVencimentoPersistenceAdapter implements AvisoVencimentoPort {

    private final AlertaVencimentoJpaRepository repository;

    @Override
    public Set<AvisoVencimento> buscarEnviados(Collection<UUID> despesaIds) {
        return repository.findByDespesaIdIn(despesaIds).stream()
                .map(entity -> new AvisoVencimento(
                        entity.getDespesaId(), entity.getDataVencimento(), entity.getMomento()))
                .collect(Collectors.toSet());
    }

    @Override
    public void registrar(List<AvisoVencimento> avisos, Instant enviadoEm) {
        repository.saveAll(avisos.stream()
                .map(aviso -> new AlertaVencimentoJpaEntity(
                        aviso.despesaId(), aviso.dataVencimento(), aviso.momento(), enviadoEm))
                .toList());
    }
}
