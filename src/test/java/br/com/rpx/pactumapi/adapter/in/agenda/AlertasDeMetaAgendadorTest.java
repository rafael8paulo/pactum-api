package br.com.rpx.pactumapi.adapter.in.agenda;

import br.com.rpx.pactumapi.domain.model.AlertaMeta;
import br.com.rpx.pactumapi.domain.model.AvisoDeVencimentos;
import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.DespesaAVencer;
import br.com.rpx.pactumapi.domain.model.MomentoVencimento;
import br.com.rpx.pactumapi.domain.model.ResultadoEnvio;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import br.com.rpx.pactumapi.domain.model.TipoAlerta;
import br.com.rpx.pactumapi.domain.model.VinculoTelegram;
import br.com.rpx.pactumapi.domain.port.in.ConsultarAlertasDevidosUseCase;
import br.com.rpx.pactumapi.domain.port.in.DesconectarTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.in.RegistrarAlertasUseCase;
import br.com.rpx.pactumapi.domain.port.out.EnviarMensagemPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertasDeMetaAgendadorTest {

    @Mock ConsultarAlertasDevidosUseCase consultar;
    @Mock RegistrarAlertasUseCase registrar;
    @Mock DesconectarTelegramUseCase desconectar;
    @Mock EnviarMensagemPort envio;
    @InjectMocks AlertasDeMetaAgendador agendador;

    private final UUID usuarioId = UUID.randomUUID();
    private final AvisoDeVencimentos vencimentos = new AvisoDeVencimentos(usuarioId, 42L, List.of(
            new DespesaAVencer(new Despesa(UUID.randomUUID(), "Luz", BigDecimal.TEN, StatusDespesa.PENDENTE,
                    YearMonth.of(2027, 1), CategoriaDespesa.OUTROS, usuarioId, null,
                    LocalDate.of(2027, 1, 8), true), MomentoVencimento.VENCE_HOJE)));

    @BeforeEach
    void preparar() {
        when(consultar.pendentesDeVerificacao())
                .thenReturn(List.of(new VinculoTelegram(usuarioId, 42L, Instant.EPOCH, null)));
        when(consultar.alertasDevidos(usuarioId)).thenReturn(List.of());
        when(consultar.vencimentosDevidos(usuarioId)).thenReturn(Optional.of(vencimentos));
    }

    private AlertaMeta alertaDeMeta() {
        AlertaMeta alerta = new AlertaMeta(usuarioId, 42L, TipoAlerta.ABAIXO, YearMonth.of(2027, 1),
                BigDecimal.TEN, BigDecimal.ONE);
        when(consultar.alertasDevidos(usuarioId)).thenReturn(List.of(alerta));
        return alerta;
    }

    @Test
    void deve_registrar_e_concluir_quando_o_aviso_de_vencimento_e_aceito() {
        when(envio.enviar(anyLong(), contains("Contas a pagar"))).thenReturn(ResultadoEnvio.ENVIADO);

        agendador.verificar();

        verify(registrar).registrarEnvio(vencimentos);
        verify(registrar).concluirVerificacao(usuarioId);
    }

    @Test
    void nao_deve_registrar_nem_concluir_quando_o_envio_falha() {
        when(envio.enviar(anyLong(), any())).thenReturn(ResultadoEnvio.FALHA);

        agendador.verificar();

        verify(registrar, never()).registrarEnvio(vencimentos);
        verify(registrar, never()).concluirVerificacao(usuarioId);
    }

    @Test
    void deve_desconectar_quando_o_bot_esta_bloqueado() {
        when(envio.enviar(anyLong(), any())).thenReturn(ResultadoEnvio.CHAT_BLOQUEADO);

        agendador.verificar();

        verify(desconectar).desconectar(usuarioId);
        verify(registrar, never()).registrarEnvio(vencimentos);
        verify(registrar, never()).concluirVerificacao(usuarioId);
    }

    @Test
    void deve_registrar_o_vencimento_aceito_quando_so_o_alerta_de_meta_falha() {
        AlertaMeta meta = alertaDeMeta();
        when(envio.enviar(anyLong(), contains("meta"))).thenReturn(ResultadoEnvio.FALHA);
        when(envio.enviar(anyLong(), contains("Contas a pagar"))).thenReturn(ResultadoEnvio.ENVIADO);

        agendador.verificar();

        // o registro é o que impede o reenvio na próxima hora (ver AvisoDeVencimentosServiceTest)
        verify(registrar).registrarEnvio(vencimentos);
        verify(registrar, never()).registrarEnvio(meta);
        verify(registrar, never()).concluirVerificacao(usuarioId);
    }
}
