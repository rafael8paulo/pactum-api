package br.com.rpx.pactumapi.domain.model;

import java.time.LocalDate;
import java.util.UUID;

/** Identifica um aviso já enviado: cada despesa, data e momento só é avisado uma vez. */
public record AvisoVencimento(UUID despesaId, LocalDate dataVencimento, MomentoVencimento momento) {}
