package br.com.rpx.pactumapi.application.mapper;

import br.com.rpx.pactumapi.application.dto.response.LinkTelegramResponse;
import br.com.rpx.pactumapi.application.dto.response.VinculoTelegramResponse;
import br.com.rpx.pactumapi.domain.model.LinkTelegram;
import br.com.rpx.pactumapi.domain.model.SituacaoTelegram;

public final class TelegramMapper {

    private TelegramMapper() {}

    public static VinculoTelegramResponse toResponse(SituacaoTelegram situacao) {
        return new VinculoTelegramResponse(situacao.disponivel(), situacao.conectado(), situacao.conectadoEm());
    }

    public static LinkTelegramResponse toResponse(LinkTelegram link) {
        return new LinkTelegramResponse(link.url(), link.expiraEm());
    }
}
