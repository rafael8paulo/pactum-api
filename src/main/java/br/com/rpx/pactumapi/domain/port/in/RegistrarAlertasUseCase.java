package br.com.rpx.pactumapi.domain.port.in;

import br.com.rpx.pactumapi.domain.model.AlertaMeta;

import java.util.UUID;

public interface RegistrarAlertasUseCase {
    /** Chamado só depois que o Telegram aceitou a mensagem. */
    void registrarEnvio(AlertaMeta alerta);

    void concluirVerificacao(UUID usuarioId);
}
