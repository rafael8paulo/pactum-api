package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.config.UseCase;
import br.com.rpx.pactumapi.domain.model.ContaRecorrente;
import br.com.rpx.pactumapi.domain.model.FormaPagamento;
import br.com.rpx.pactumapi.domain.model.ProximaCobranca;
import br.com.rpx.pactumapi.domain.model.ProximasCobrancas;
import br.com.rpx.pactumapi.domain.model.ResumoContasRecorrentes;
import br.com.rpx.pactumapi.domain.model.StatusContaRecorrente;
import br.com.rpx.pactumapi.domain.model.TotalPorFormaPagamento;
import br.com.rpx.pactumapi.domain.port.in.ConsultarProximasCobrancasUseCase;
import br.com.rpx.pactumapi.domain.port.in.ConsultarResumoContasRecorrentesUseCase;
import br.com.rpx.pactumapi.domain.port.out.BuscarContasRecorrentesPort;
import br.com.rpx.pactumapi.domain.port.out.BuscarFormasPagamentoPort;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@UseCase
@RequiredArgsConstructor
public class ResumoContasRecorrentesService implements
        ConsultarResumoContasRecorrentesUseCase, ConsultarProximasCobrancasUseCase {

    private static final Comparator<ProximaCobranca> ORDEM_DAS_COBRANCAS = Comparator
            .comparing(ProximaCobranca::data)
            .thenComparing(cobranca -> cobranca.contaRecorrente().descricao())
            .thenComparing(cobranca -> cobranca.contaRecorrente().id());

    private final BuscarContasRecorrentesPort buscarContasRecorrentesPort;
    private final BuscarFormasPagamentoPort buscarFormasPagamentoPort;
    private final Clock clock;

    @Override
    public ResumoContasRecorrentes consultar(UUID usuarioId) {
        List<ContaRecorrente> ativas = buscarContasRecorrentesPort.buscarPorFiltros(StatusContaRecorrente.ATIVA, usuarioId);

        BigDecimal totalMensalRecorrente = ativas.stream()
                .map(ContaRecorrente::custoMensal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<UUID, BigDecimal> totalPorFormaId = new LinkedHashMap<>();
        ativas.forEach(conta -> totalPorFormaId.merge(conta.formaPagamentoId(), conta.custoMensal(), BigDecimal::add));

        Map<UUID, String> nomePorFormaId = buscarFormasPagamentoPort.listarPorUsuario(usuarioId).stream()
                .collect(Collectors.toMap(FormaPagamento::id, FormaPagamento::nome));

        List<TotalPorFormaPagamento> porFormaPagamento = totalPorFormaId.entrySet().stream()
                .map(entry -> new TotalPorFormaPagamento(entry.getKey(), nomePorFormaId.get(entry.getKey()), entry.getValue()))
                .toList();

        return new ResumoContasRecorrentes(totalMensalRecorrente, porFormaPagamento);
    }

    @Override
    public ProximasCobrancas consultar(int dias, UUID usuarioId) {
        LocalDate hoje = LocalDate.now(clock);
        LocalDate limite = hoje.plusDays(dias);
        List<ProximaCobranca> cobrancas = buscarContasRecorrentesPort
                .buscarPorFiltros(StatusContaRecorrente.ATIVA, usuarioId).stream()
                .flatMap(conta -> conta.cobrancasEntre(hoje, limite).stream()
                        .map(data -> new ProximaCobranca(conta, data)))
                .sorted(ORDEM_DAS_COBRANCAS)
                .toList();
        return new ProximasCobrancas(cobrancas);
    }
}
