package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.config.UseCase;
import br.com.rpx.pactumapi.domain.model.ContaRecorrente;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.port.in.GerarLancamentosRecorrentesUseCase;
import br.com.rpx.pactumapi.domain.port.out.BuscarContasRecorrentesPort;
import br.com.rpx.pactumapi.domain.port.out.BuscarDespesasPort;
import br.com.rpx.pactumapi.domain.port.out.SalvarDespesaPort;

import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@UseCase
public class GerarLancamentosRecorrentesService implements GerarLancamentosRecorrentesUseCase {

    private final BuscarContasRecorrentesPort buscarContasRecorrentesPort;
    private final BuscarDespesasPort buscarDespesasPort;
    private final SalvarDespesaPort salvarDespesaPort;

    public GerarLancamentosRecorrentesService(BuscarContasRecorrentesPort buscarContasRecorrentesPort,
                                              BuscarDespesasPort buscarDespesasPort,
                                              SalvarDespesaPort salvarDespesaPort) {
        this.buscarContasRecorrentesPort = buscarContasRecorrentesPort;
        this.buscarDespesasPort = buscarDespesasPort;
        this.salvarDespesaPort = salvarDespesaPort;
    }

    @Override
    public List<Despesa> gerar(YearMonth competencia, UUID usuarioId) {
        // a trava vem antes: um pedido simultâneo espera aqui e depois enxerga o que já foi gerado
        List<ContaRecorrente> ativas = buscarContasRecorrentesPort.buscarAtivasParaAtualizacao(usuarioId);
        Set<UUID> jaGeradas = buscarDespesasPort.contasComDespesaGerada(competencia, usuarioId);
        List<Despesa> novas = ativas.stream()
                .filter(conta -> conta.cobreCompetencia(competencia))
                .filter(conta -> ElegibilidadeCompetencia.eligivel(conta, competencia))
                .filter(conta -> !jaGeradas.contains(conta.id()))
                .map(conta -> GeradorDespesaRecorrente.gerar(conta, competencia))
                .toList();
        return novas.isEmpty() ? List.of() : salvarDespesaPort.salvarTodas(novas);
    }
}
