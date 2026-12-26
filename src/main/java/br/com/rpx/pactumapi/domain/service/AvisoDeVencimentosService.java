package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.config.UseCase;
import br.com.rpx.pactumapi.domain.model.AvisoDeVencimentos;
import br.com.rpx.pactumapi.domain.model.AvisoVencimento;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.DespesaAVencer;
import br.com.rpx.pactumapi.domain.model.MomentoVencimento;
import br.com.rpx.pactumapi.domain.model.VinculoTelegram;
import br.com.rpx.pactumapi.domain.port.out.AvisoVencimentoPort;
import br.com.rpx.pactumapi.domain.port.out.BuscarDespesasPort;
import lombok.RequiredArgsConstructor;

import java.text.Collator;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Despesas pendentes perto do vencimento que o usuário ainda não foi avisado. */
@UseCase
@RequiredArgsConstructor
public class AvisoDeVencimentosService {

    private final BuscarDespesasPort buscarDespesasPort;
    private final AvisoVencimentoPort avisoPort;
    private final Clock clock;

    public Optional<AvisoDeVencimentos> devidos(VinculoTelegram vinculo) {
        LocalDate hoje = LocalDate.now(clock);
        List<LocalDate> datas = Arrays.stream(MomentoVencimento.values())
                .map(momento -> hoje.plusDays(momento.diasAteOVencimento()))
                .toList();
        List<Despesa> pendentes = buscarDespesasPort.buscarPendentesComVencimentoEm(datas, vinculo.usuarioId());
        if (pendentes.isEmpty()) {
            return Optional.empty();
        }
        List<DespesaAVencer> itens = naoAvisadas(pendentes, hoje);
        return itens.isEmpty()
                ? Optional.empty()
                : Optional.of(new AvisoDeVencimentos(vinculo.usuarioId(), vinculo.chatId(), itens));
    }

    public void registrarEnvio(AvisoDeVencimentos aviso) {
        avisoPort.registrar(aviso.itens().stream().map(DespesaAVencer::aviso).toList(), clock.instant());
    }

    private List<DespesaAVencer> naoAvisadas(List<Despesa> pendentes, LocalDate hoje) {
        List<UUID> ids = pendentes.stream().map(Despesa::id).toList();
        Set<AvisoVencimento> enviados = avisoPort.buscarEnviados(ids);
        return pendentes.stream()
                .map(despesa -> new DespesaAVencer(despesa, momento(despesa, hoje)))
                .filter(item -> !enviados.contains(item.aviso()))
                .sorted(ordemDaMensagem())
                .toList();
    }

    private static MomentoVencimento momento(Despesa despesa, LocalDate hoje) {
        long dias = ChronoUnit.DAYS.between(hoje, despesa.dataVencimento());
        return Arrays.stream(MomentoVencimento.values())
                .filter(momento -> momento.diasAteOVencimento() == dias)
                .findFirst()
                .orElseThrow();
    }

    private static Comparator<DespesaAVencer> ordemDaMensagem() {
        Collator alfabetica = Collator.getInstance(new Locale("pt", "BR"));
        return Comparator.comparing(DespesaAVencer::momento)
                .thenComparing(item -> item.despesa().dataVencimento())
                .thenComparing(item -> item.despesa().descricao(), alfabetica::compare);
    }
}
