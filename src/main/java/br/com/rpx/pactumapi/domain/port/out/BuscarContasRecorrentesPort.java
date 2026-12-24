package br.com.rpx.pactumapi.domain.port.out;

import br.com.rpx.pactumapi.domain.model.ContaRecorrente;
import br.com.rpx.pactumapi.domain.model.StatusContaRecorrente;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BuscarContasRecorrentesPort {
    Optional<ContaRecorrente> buscarPorId(UUID id);
    List<ContaRecorrente> buscarPorFiltros(StatusContaRecorrente status, UUID usuarioId);
    boolean existePorUsuario(UUID usuarioId);
    /** Trava a conta até o fim da transação. Deve ser a primeira leitura da operação. */
    Optional<ContaRecorrente> buscarPorIdParaAtualizacao(UUID id);
    /** Como {@link #buscarPorIdParaAtualizacao}, para todas as contas ativas do usuário, em ordem de id. */
    List<ContaRecorrente> buscarAtivasParaAtualizacao(UUID usuarioId);
}
