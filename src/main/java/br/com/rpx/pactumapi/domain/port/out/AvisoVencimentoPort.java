package br.com.rpx.pactumapi.domain.port.out;

import br.com.rpx.pactumapi.domain.model.AvisoVencimento;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface AvisoVencimentoPort {
    Set<AvisoVencimento> buscarEnviados(Collection<UUID> despesaIds);

    void registrar(List<AvisoVencimento> avisos, Instant enviadoEm);
}
