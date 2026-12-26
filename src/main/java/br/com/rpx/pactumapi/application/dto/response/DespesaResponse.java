package br.com.rpx.pactumapi.application.dto.response;

import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

public record DespesaResponse(
        UUID id,
        String descricao,
        BigDecimal valor,
        StatusDespesa status,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM") YearMonth competencia,
        CategoriaDespesa categoria,
        UUID contaRecorrenteId,
        LocalDate dataVencimento,
        @Schema(description = "Pendente com vencimento anterior a hoje em America/Sao_Paulo")
        boolean vencida,
        @Schema(description = "Data definida pelo sistema, que acompanha a troca de competência")
        boolean vencimentoAutomatico
) {}
