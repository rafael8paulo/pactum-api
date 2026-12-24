package br.com.rpx.pactumapi.application.dto.request;

import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.FrequenciaCobranca;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

public record CadastrarContaRecorrenteRequest(
        @NotBlank @Size(max = 100) String descricao,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal valorPadrao,
        @NotNull CategoriaDespesa categoria,
        @Min(1) @Max(31) Integer diaVencimento,
        @NotNull @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM") YearMonth competenciaInicio,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM") YearMonth competenciaFim,
        FrequenciaCobranca frequencia,
        @NotNull LocalDate dataBaseCobranca,
        UUID formaPagamentoId
) {
    public FrequenciaCobranca frequencia() {
        return frequencia == null ? FrequenciaCobranca.MENSAL : frequencia;
    }
}
