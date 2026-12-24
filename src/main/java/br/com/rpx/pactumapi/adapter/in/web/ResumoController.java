package br.com.rpx.pactumapi.adapter.in.web;

import br.com.rpx.pactumapi.application.dto.response.HistoricoAnualResponse;
import br.com.rpx.pactumapi.application.dto.response.ResumoMensalResponse;
import br.com.rpx.pactumapi.application.mapper.ResumoMapper;
import br.com.rpx.pactumapi.config.security.UsuarioAutenticadoResolver;
import br.com.rpx.pactumapi.domain.port.in.ConsultarHistoricoAnualUseCase;
import br.com.rpx.pactumapi.domain.port.in.ConsultarResumoMensalUseCase;
import br.com.rpx.pactumapi.domain.port.in.ConsultarSerieMensalUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/resumo")
@Tag(name = "Resumo", description = "Consolidação mensal e histórico anual")
public class ResumoController {

    private final ConsultarResumoMensalUseCase resumoMensalUseCase;
    private final ConsultarHistoricoAnualUseCase historicoAnualUseCase;
    private final ConsultarSerieMensalUseCase serieMensalUseCase;
    private final UsuarioAutenticadoResolver usuarioAutenticadoResolver;

    public ResumoController(ConsultarResumoMensalUseCase resumoMensalUseCase,
                            ConsultarHistoricoAnualUseCase historicoAnualUseCase,
                            ConsultarSerieMensalUseCase serieMensalUseCase,
                            UsuarioAutenticadoResolver usuarioAutenticadoResolver) {
        this.resumoMensalUseCase = resumoMensalUseCase;
        this.historicoAnualUseCase = historicoAnualUseCase;
        this.serieMensalUseCase = serieMensalUseCase;
        this.usuarioAutenticadoResolver = usuarioAutenticadoResolver;
    }

    @Operation(summary = "Consultar resumo mensal")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Resumo retornado"),
            @ApiResponse(responseCode = "400", description = "Parâmetro competencia ausente ou inválido")
    })
    @GetMapping
    public ResponseEntity<ResumoMensalResponse> resumoMensal(
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth competencia) {
        UUID usuarioId = usuarioAutenticadoResolver.getUsuarioId();
        return ResponseEntity.ok(ResumoMapper.toResponse(resumoMensalUseCase.consultar(competencia, usuarioId)));
    }

    @Operation(summary = "Consultar os totais de cada mês de um intervalo (até 24 meses)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Um item por mês, em ordem crescente"),
            @ApiResponse(responseCode = "400", description = "Parâmetro ausente ou malformado"),
            @ApiResponse(responseCode = "422", description = "Intervalo invertido, longo demais ou fora dos anos aceitos")
    })
    @GetMapping("/serie")
    public ResponseEntity<List<ResumoMensalResponse>> serie(
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth de,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth ate) {
        UUID usuarioId = usuarioAutenticadoResolver.getUsuarioId();
        return ResponseEntity.ok(serieMensalUseCase.consultarSerie(de, ate, usuarioId).stream()
                .map(ResumoMapper::toResponse)
                .toList());
    }

    @Operation(summary = "Consultar histórico anual")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Histórico retornado"),
            @ApiResponse(responseCode = "400", description = "Parâmetro ano ausente ou inválido")
    })
    @GetMapping("/anual")
    public ResponseEntity<HistoricoAnualResponse> historicoAnual(@RequestParam @Min(2000) @Max(2100) int ano) {
        UUID usuarioId = usuarioAutenticadoResolver.getUsuarioId();
        return ResponseEntity.ok(ResumoMapper.toHistoricoResponse(ano, historicoAnualUseCase.consultar(ano, usuarioId)));
    }
}
