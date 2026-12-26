package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.config.UseCase;
import br.com.rpx.pactumapi.domain.exception.ContaRecorrenteNaoEncontradaException;
import br.com.rpx.pactumapi.domain.exception.DespesaNaoEncontradaException;
import br.com.rpx.pactumapi.domain.exception.LancamentoDuplicadoException;
import br.com.rpx.pactumapi.domain.exception.RegraDeNegocioException;
import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.ContaRecorrente;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import br.com.rpx.pactumapi.domain.model.VencimentoPadrao;
import br.com.rpx.pactumapi.domain.port.in.AtualizarStatusDespesaUseCase;
import br.com.rpx.pactumapi.domain.port.in.CadastrarDespesaUseCase;
import br.com.rpx.pactumapi.domain.port.in.ConsultarVencimentoPadraoUseCase;
import br.com.rpx.pactumapi.domain.port.in.EditarDespesaUseCase;
import br.com.rpx.pactumapi.domain.port.in.ListarDespesasUseCase;
import br.com.rpx.pactumapi.domain.port.in.RemoverDespesaUseCase;
import br.com.rpx.pactumapi.domain.port.out.BuscarContasRecorrentesPort;
import br.com.rpx.pactumapi.domain.port.out.BuscarDespesasPort;
import br.com.rpx.pactumapi.domain.port.out.RemoverDespesaPort;
import br.com.rpx.pactumapi.domain.port.out.SalvarDespesaPort;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

@UseCase
public class DespesaService implements
        CadastrarDespesaUseCase,
        ListarDespesasUseCase,
        AtualizarStatusDespesaUseCase,
        EditarDespesaUseCase,
        RemoverDespesaUseCase,
        ConsultarVencimentoPadraoUseCase {

    private static final LocalDate VENCIMENTO_MINIMO = LocalDate.of(2000, 1, 1);
    private static final LocalDate VENCIMENTO_MAXIMO = LocalDate.of(2100, 12, 31);

    private final SalvarDespesaPort salvarPort;
    private final BuscarDespesasPort buscarPort;
    private final RemoverDespesaPort removerPort;
    private final BuscarContasRecorrentesPort buscarContasPort;

    public DespesaService(SalvarDespesaPort salvarPort,
                          BuscarDespesasPort buscarPort,
                          RemoverDespesaPort removerPort,
                          BuscarContasRecorrentesPort buscarContasPort) {
        this.salvarPort = salvarPort;
        this.buscarPort = buscarPort;
        this.removerPort = removerPort;
        this.buscarContasPort = buscarContasPort;
    }

    @Override
    public Despesa cadastrar(Despesa despesa, UUID usuarioId) {
        Vencimento vencimento = informouVencimento(despesa)
                ? escolhido(despesa.dataVencimento())
                : padrao(null, despesa.competencia());
        Despesa comUsuario = new Despesa(null, despesa.descricao(), despesa.valor(),
                despesa.status(), despesa.competencia(), despesa.categoria(), usuarioId, null,
                vencimento.data(), vencimento.automatico());
        return salvarPort.salvar(comUsuario);
    }

    @Override
    public List<Despesa> listar(YearMonth competencia, CategoriaDespesa categoria, StatusDespesa status, UUID usuarioId) {
        return buscarPort.buscarPorFiltros(competencia, categoria, status, usuarioId);
    }

    @Override
    public Despesa atualizar(UUID id, StatusDespesa status, UUID usuarioId) {
        Despesa existente = buscarPorIdEValidarDono(id, usuarioId);
        Despesa atualizada = new Despesa(existente.id(), existente.descricao(), existente.valor(),
                status, existente.competencia(), existente.categoria(), usuarioId, existente.contaRecorrenteId(),
                existente.dataVencimento(), existente.vencimentoAutomatico());
        return salvarPort.salvar(atualizada);
    }

    @Override
    public Despesa editar(UUID id, Despesa despesa, UUID usuarioId) {
        Despesa existente = buscarPorIdEValidarDono(id, usuarioId);
        recusarCompetenciaOcupada(existente, despesa.competencia());
        Vencimento vencimento = vencimentoDaEdicao(existente, despesa);
        Despesa editada = new Despesa(id, despesa.descricao(), despesa.valor(),
                despesa.status(), despesa.competencia(), despesa.categoria(), usuarioId, existente.contaRecorrenteId(),
                vencimento.data(), vencimento.automatico());
        return salvarPort.salvar(editada);
    }

    @Override
    public void remover(UUID id, UUID usuarioId) {
        buscarPorIdEValidarDono(id, usuarioId);
        removerPort.remover(id);
    }

    @Override
    public LocalDate consultarVencimentoPadrao(YearMonth competencia, UUID contaRecorrenteId, UUID usuarioId) {
        if (contaRecorrenteId == null) {
            return VencimentoPadrao.para(null, competencia);
        }
        ContaRecorrente conta = buscarContasPort.buscarPorId(contaRecorrenteId)
                .filter(encontrada -> encontrada.usuarioId().equals(usuarioId))
                .orElseThrow(() -> new ContaRecorrenteNaoEncontradaException(contaRecorrenteId));
        return VencimentoPadrao.para(conta, competencia);
    }

    /** Sem data informada, a automática acompanha a competência e a escolhida é mantida. */
    private Vencimento vencimentoDaEdicao(Despesa existente, Despesa edicao) {
        if (informouVencimento(edicao)) {
            return escolhido(edicao.dataVencimento());
        }
        boolean mudouDeMes = !existente.competencia().equals(edicao.competencia());
        if (mudouDeMes && existente.vencimentoAutomatico()) {
            return padrao(contaDe(existente), edicao.competencia());
        }
        return new Vencimento(existente.dataVencimento(), existente.vencimentoAutomatico());
    }

    private ContaRecorrente contaDe(Despesa despesa) {
        if (despesa.contaRecorrenteId() == null) {
            return null;
        }
        return buscarContasPort.buscarPorId(despesa.contaRecorrenteId()).orElse(null);
    }

    private static boolean informouVencimento(Despesa despesa) {
        return despesa.dataVencimento() != null && !despesa.vencimentoAutomatico();
    }

    private static Vencimento padrao(ContaRecorrente conta, YearMonth competencia) {
        return new Vencimento(VencimentoPadrao.para(conta, competencia), true);
    }

    private static Vencimento escolhido(LocalDate data) {
        if (data.isBefore(VENCIMENTO_MINIMO) || data.isAfter(VENCIMENTO_MAXIMO)) {
            throw new RegraDeNegocioException("O vencimento deve estar entre 01/01/2000 e 31/12/2100");
        }
        return new Vencimento(data, false);
    }

    private void recusarCompetenciaOcupada(Despesa existente, YearMonth destino) {
        boolean mudouDeMes = !existente.competencia().equals(destino);
        if (existente.contaRecorrenteId() != null && mudouDeMes
                && buscarPort.competenciasGeradas(existente.contaRecorrenteId()).contains(destino)) {
            throw new LancamentoDuplicadoException();
        }
    }

    private Despesa buscarPorIdEValidarDono(UUID id, UUID usuarioId) {
        Despesa existente = buscarPort.buscarPorId(id)
                .orElseThrow(() -> new DespesaNaoEncontradaException(id));
        if (!existente.usuarioId().equals(usuarioId)) {
            throw new DespesaNaoEncontradaException(id);
        }
        return existente;
    }

    private record Vencimento(LocalDate data, boolean automatico) {}
}
