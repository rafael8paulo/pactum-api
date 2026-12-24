package br.com.rpx.pactumapi.domain.port.out;

import br.com.rpx.pactumapi.domain.model.RegistroAlerta;

import java.time.YearMonth;
import java.util.Optional;
import java.util.UUID;

public interface RegistroAlertaPort {
    Optional<RegistroAlerta> buscar(UUID usuarioId, YearMonth competencia);

    void salvar(RegistroAlerta registro);
}
