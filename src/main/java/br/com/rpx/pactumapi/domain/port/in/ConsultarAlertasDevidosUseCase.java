package br.com.rpx.pactumapi.domain.port.in;

import br.com.rpx.pactumapi.domain.model.AlertaMeta;
import br.com.rpx.pactumapi.domain.model.VinculoTelegram;

import java.util.List;
import java.util.UUID;

public interface ConsultarAlertasDevidosUseCase {
    /** Vínculos que ainda não passaram pela verificação de hoje. */
    List<VinculoTelegram> pendentesDeVerificacao();

    /** Vazio quando o usuário já não está conectado. */
    List<AlertaMeta> alertasDevidos(UUID usuarioId);
}
