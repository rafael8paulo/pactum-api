package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.config.UseCase;
import br.com.rpx.pactumapi.domain.model.ConfiguracaoInicial;
import br.com.rpx.pactumapi.domain.port.in.ConsultarConfiguracaoInicialUseCase;
import br.com.rpx.pactumapi.domain.port.out.BuscarContasRecorrentesPort;
import br.com.rpx.pactumapi.domain.port.out.BuscarFormasPagamentoPort;
import br.com.rpx.pactumapi.domain.port.out.BuscarReceitasPort;
import lombok.RequiredArgsConstructor;

import java.util.UUID;

@UseCase
@RequiredArgsConstructor
public class ConfiguracaoInicialService implements ConsultarConfiguracaoInicialUseCase {

    private final BuscarFormasPagamentoPort buscarFormasPagamentoPort;
    private final BuscarReceitasPort buscarReceitasPort;
    private final BuscarContasRecorrentesPort buscarContasRecorrentesPort;

    @Override
    public ConfiguracaoInicial consultar(UUID usuarioId) {
        return new ConfiguracaoInicial(
                buscarFormasPagamentoPort.existePorUsuario(usuarioId),
                buscarReceitasPort.existePorUsuario(usuarioId),
                buscarContasRecorrentesPort.existePorUsuario(usuarioId));
    }
}
