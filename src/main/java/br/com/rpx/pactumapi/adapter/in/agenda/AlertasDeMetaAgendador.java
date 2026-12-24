package br.com.rpx.pactumapi.adapter.in.agenda;

import br.com.rpx.pactumapi.config.telegram.ConditionalOnTelegram;
import br.com.rpx.pactumapi.domain.model.AlertaMeta;
import br.com.rpx.pactumapi.domain.model.VinculoTelegram;
import br.com.rpx.pactumapi.domain.port.in.ConsultarAlertasDevidosUseCase;
import br.com.rpx.pactumapi.domain.port.in.DesconectarTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.in.RegistrarAlertasUseCase;
import br.com.rpx.pactumapi.domain.port.out.EnviarMensagemPort;
import br.com.rpx.pactumapi.domain.service.TextoDeAlerta;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Roda de hora em hora, das 8h às 21h, e só verifica quem ainda não foi verificado no dia: assim
 * uma indisponibilidade não faz perder o dia. O envio fica fora das transações dos casos de uso.
 */
@Slf4j
@Component
@ConditionalOnTelegram
@RequiredArgsConstructor
public class AlertasDeMetaAgendador {

    private final ConsultarAlertasDevidosUseCase consultarUseCase;
    private final RegistrarAlertasUseCase registrarUseCase;
    private final DesconectarTelegramUseCase desconectarUseCase;
    private final EnviarMensagemPort enviarMensagemPort;

    @Scheduled(cron = "${pactum.telegram.cron:0 0 8-21 * * *}", zone = "America/Sao_Paulo")
    public void verificar() {
        for (VinculoTelegram vinculo : consultarUseCase.pendentesDeVerificacao()) {
            try {
                verificar(vinculo.usuarioId());
            } catch (RuntimeException e) {
                log.error("Falha ao verificar a meta do usuário {}", vinculo.usuarioId(), e);
            }
        }
    }

    private void verificar(UUID usuarioId) {
        boolean tudoEnviado = true;
        for (AlertaMeta alerta : consultarUseCase.alertasDevidos(usuarioId)) {
            switch (enviarMensagemPort.enviar(alerta.chatId(), TextoDeAlerta.de(alerta))) {
                case ENVIADO -> registrarUseCase.registrarEnvio(alerta);
                case CHAT_BLOQUEADO -> {
                    desconectarUseCase.desconectar(usuarioId);
                    return;
                }
                case FALHA -> tudoEnviado = false;
            }
        }
        if (tudoEnviado) {
            registrarUseCase.concluirVerificacao(usuarioId);
        }
    }
}
