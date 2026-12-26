package br.com.rpx.pactumapi.application.dto.request;

import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

public record CadastrarDespesaRequest(
        @NotBlank @Size(max = 100) String descricao,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal valor,
        @NotNull StatusDespesa status,
        @NotNull @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM") YearMonth competencia,
        @NotNull CategoriaDespesa categoria,
        // estrito: recusa data inexistente, texto vazio e número
        @JsonFormat(lenient = OptBoolean.FALSE) LocalDate dataVencimento
) {}
