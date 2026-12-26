package br.com.rpx.pactumapi.domain.port.in;

import br.com.rpx.pactumapi.domain.model.AlertaMeta;
import br.com.rpx.pactumapi.domain.model.AvisoDeVencimentos;

import java.util.UUID;

public interface RegistrarAlertasUseCase {
    /** Chamado só depois que o Telegram aceitou a mensagem. */
    void registrarEnvio(AlertaMeta alerta);

    /** Registra todas as despesas do aviso, inclusive as que ficaram fora do texto. */
    void registrarEnvio(AvisoDeVencimentos aviso);

    void concluirVerificacao(UUID usuarioId);
}
