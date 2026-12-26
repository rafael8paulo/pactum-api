package br.com.rpx.pactumapi.adapter.in.agenda;

import br.com.rpx.pactumapi.config.telegram.ConditionalOnTelegram;
import br.com.rpx.pactumapi.domain.model.VinculoTelegram;
import br.com.rpx.pactumapi.domain.port.in.ConsultarAlertasDevidosUseCase;
import br.com.rpx.pactumapi.domain.port.in.DesconectarTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.in.RegistrarAlertasUseCase;
import br.com.rpx.pactumapi.domain.port.out.EnviarMensagemPort;
import br.com.rpx.pactumapi.domain.service.TextoDeAlerta;
import br.com.rpx.pactumapi.domain.service.TextoDeVencimentos;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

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
                log.error("Falha ao verificar os alertas do usuário {}", vinculo.usuarioId(), e);
            }
        }
    }

    private void verificar(UUID usuarioId) {
        boolean tudoEnviado = true;
        for (Envio envio : enviosDevidos(usuarioId)) {
            switch (enviarMensagemPort.enviar(envio.chatId(), envio.texto())) {
                case ENVIADO -> envio.registrar().run();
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

    private List<Envio> enviosDevidos(UUID usuarioId) {
        Stream<Envio> metas = consultarUseCase.alertasDevidos(usuarioId).stream()
                .map(alerta -> new Envio(alerta.chatId(), TextoDeAlerta.de(alerta),
                        () -> registrarUseCase.registrarEnvio(alerta)));
        Stream<Envio> vencimentos = consultarUseCase.vencimentosDevidos(usuarioId).stream()
                .map(aviso -> new Envio(aviso.chatId(), TextoDeVencimentos.de(aviso),
                        () -> registrarUseCase.registrarEnvio(aviso)));
        return Stream.concat(metas, vencimentos).toList();
    }

    private record Envio(long chatId, String texto, Runnable registrar) {}
}
