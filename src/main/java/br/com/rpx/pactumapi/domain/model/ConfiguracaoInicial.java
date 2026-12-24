package br.com.rpx.pactumapi.domain.model;

/** Passos da configuração da conta que o usuário já concluiu. */
public record ConfiguracaoInicial(boolean formaPagamento, boolean renda, boolean contasFixas) {}
