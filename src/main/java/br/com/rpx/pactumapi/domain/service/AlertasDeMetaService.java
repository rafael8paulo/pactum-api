package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.config.UseCase;
import br.com.rpx.pactumapi.domain.model.AlertaMeta;
import br.com.rpx.pactumapi.domain.model.AvisoDeVencimentos;
import br.com.rpx.pactumapi.domain.model.MetaEconomia;
import br.com.rpx.pactumapi.domain.model.RegistroAlerta;
import br.com.rpx.pactumapi.domain.model.ResumoMensal;
import br.com.rpx.pactumapi.domain.model.SituacaoAlerta;
import br.com.rpx.pactumapi.domain.model.TipoAlerta;
import br.com.rpx.pactumapi.domain.model.VinculoTelegram;
import br.com.rpx.pactumapi.domain.port.in.ConsultarAlertasDevidosUseCase;
import br.com.rpx.pactumapi.domain.port.in.ConsultarResumoMensalUseCase;
import br.com.rpx.pactumapi.domain.port.in.RegistrarAlertasUseCase;
import br.com.rpx.pactumapi.domain.port.out.BuscarMetaEconomiaPort;
import br.com.rpx.pactumapi.domain.port.out.RegistroAlertaPort;
import br.com.rpx.pactumapi.domain.port.out.VinculoTelegramPort;
import lombok.RequiredArgsConstructor;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

@UseCase
@RequiredArgsConstructor
public class AlertasDeMetaService implements ConsultarAlertasDevidosUseCase, RegistrarAlertasUseCase {

    private final VinculoTelegramPort vinculoPort;
    private final RegistroAlertaPort registroPort;
    private final BuscarMetaEconomiaPort buscarMetaPort;
    private final ConsultarResumoMensalUseCase resumoMensalUseCase;
    private final AvisoDeVencimentosService avisoDeVencimentos;
    private final Clock clock;

    @Override
    public List<VinculoTelegram> pendentesDeVerificacao() {
        return vinculoPort.listarSemVerificacaoDesde(LocalDate.now(clock));
    }

    @Override
    public List<AlertaMeta> alertasDevidos(UUID usuarioId) {
        return vinculoPort.buscarPorUsuario(usuarioId)
                .map(vinculo -> Stream.of(fechamento(vinculo), mesCorrente(vinculo))
                        .flatMap(Optional::stream)
                        .toList())
                .orElseGet(List::of);
    }

    @Override
    public Optional<AvisoDeVencimentos> vencimentosDevidos(UUID usuarioId) {
        return vinculoPort.buscarPorUsuario(usuarioId).flatMap(avisoDeVencimentos::devidos);
    }

    @Override
    public void registrarEnvio(AvisoDeVencimentos aviso) {
        avisoDeVencimentos.registrarEnvio(aviso);
    }

    @Override
    public void registrarEnvio(AlertaMeta alerta) {
        RegistroAlerta registro = registro(alerta.usuarioId(), alerta.competencia());
        registroPort.salvar(switch (alerta.tipo()) {
            case ABAIXO -> registro.comSituacao(SituacaoAlerta.ABAIXO);
            case ALCANCADA -> registro.comSituacao(SituacaoAlerta.ALCANCADA);
            case FECHAMENTO -> registro.comFechamentoEnviado(clock.instant());
        });
    }

    @Override
    public void concluirVerificacao(UUID usuarioId) {
        vinculoPort.registrarVerificacao(usuarioId, LocalDate.now(clock));
    }

    /** Resultado do mês anterior, desde que ele ainda estivesse aberto quando o usuário conectou. */
    private Optional<AlertaMeta> fechamento(VinculoTelegram vinculo) {
        YearMonth anterior = YearMonth.now(clock).minusMonths(1);
        YearMonth conexao = YearMonth.from(vinculo.conectadoEm().atZone(clock.getZone()));
        if (conexao.isAfter(anterior)
                || registro(vinculo.usuarioId(), anterior).fechamentoEnviadoEm() != null) {
            return Optional.empty();
        }
        return buscarMetaPort.buscarPorCompetencia(anterior, vinculo.usuarioId())
                .map(meta -> alerta(vinculo, TipoAlerta.FECHAMENTO, meta, resumo(vinculo, anterior)));
    }

    private Optional<AlertaMeta> mesCorrente(VinculoTelegram vinculo) {
        YearMonth atual = YearMonth.now(clock);
        return buscarMetaPort.buscarPorCompetencia(atual, vinculo.usuarioId())
                .flatMap(meta -> mudancaDeSituacao(vinculo, meta, resumo(vinculo, atual)));
    }

    private Optional<AlertaMeta> mudancaDeSituacao(VinculoTelegram vinculo, MetaEconomia meta, ResumoMensal resumo) {
        SituacaoAlerta avisada = registro(vinculo.usuarioId(), meta.competencia()).situacao();
        boolean abaixo = resumo.saldo().compareTo(meta.valor()) < 0;
        if (abaixo && resumo.totalReceitas().signum() > 0 && avisada != SituacaoAlerta.ABAIXO) {
            return Optional.of(alerta(vinculo, TipoAlerta.ABAIXO, meta, resumo));
        }
        if (!abaixo && avisada == SituacaoAlerta.ABAIXO) {
            return Optional.of(alerta(vinculo, TipoAlerta.ALCANCADA, meta, resumo));
        }
        return Optional.empty();
    }

    private ResumoMensal resumo(VinculoTelegram vinculo, YearMonth competencia) {
        return resumoMensalUseCase.consultar(competencia, vinculo.usuarioId());
    }

    private RegistroAlerta registro(UUID usuarioId, YearMonth competencia) {
        return registroPort.buscar(usuarioId, competencia)
                .orElseGet(() -> RegistroAlerta.vazio(usuarioId, competencia));
    }

    private static AlertaMeta alerta(VinculoTelegram vinculo, TipoAlerta tipo, MetaEconomia meta,
                                     ResumoMensal resumo) {
        return new AlertaMeta(vinculo.usuarioId(), vinculo.chatId(), tipo, meta.competencia(),
                meta.valor(), resumo.saldo());
    }
}
