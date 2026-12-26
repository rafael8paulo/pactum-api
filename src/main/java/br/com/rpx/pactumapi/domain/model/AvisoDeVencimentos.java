package br.com.rpx.pactumapi.domain.model;

import java.util.List;
import java.util.UUID;

/** Uma mensagem a enviar: os itens já vêm na ordem de momento, vencimento e descrição. */
public record AvisoDeVencimentos(UUID usuarioId, long chatId, List<DespesaAVencer> itens) {}
