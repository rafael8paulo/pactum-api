package br.com.rpx.pactumapi.domain.port.in;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

public interface ConsultarVencimentoPadraoUseCase {
    /** @param contaRecorrenteId conta vinculada à despesa, ou {@code null} */
    LocalDate consultarVencimentoPadrao(YearMonth competencia, UUID contaRecorrenteId, UUID usuarioId);
}
