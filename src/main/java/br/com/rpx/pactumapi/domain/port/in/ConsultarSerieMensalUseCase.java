package br.com.rpx.pactumapi.domain.port.in;

import br.com.rpx.pactumapi.domain.model.ResumoMensal;

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

public interface ConsultarSerieMensalUseCase {
    List<ResumoMensal> consultarSerie(YearMonth de, YearMonth ate, UUID usuarioId);
}
