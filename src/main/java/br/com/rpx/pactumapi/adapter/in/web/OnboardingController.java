package br.com.rpx.pactumapi.adapter.in.web;

import br.com.rpx.pactumapi.application.dto.response.OnboardingStatusResponse;
import br.com.rpx.pactumapi.config.security.UsuarioAutenticadoResolver;
import br.com.rpx.pactumapi.domain.model.ConfiguracaoInicial;
import br.com.rpx.pactumapi.domain.port.in.ConsultarConfiguracaoInicialUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/onboarding")
@RequiredArgsConstructor
@Tag(name = "Onboarding", description = "Configuração inicial da conta")
public class OnboardingController {

    private final ConsultarConfiguracaoInicialUseCase configuracaoInicialUseCase;
    private final UsuarioAutenticadoResolver usuarioAutenticadoResolver;

    @Operation(summary = "Consultar os passos de configuração já concluídos")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estado retornado"),
            @ApiResponse(responseCode = "401", description = "Não autenticado")
    })
    @GetMapping("/status")
    public ResponseEntity<OnboardingStatusResponse> status() {
        ConfiguracaoInicial estado = configuracaoInicialUseCase.consultar(usuarioAutenticadoResolver.getUsuarioId());
        return ResponseEntity.ok(new OnboardingStatusResponse(
                estado.formaPagamento(), estado.renda(), estado.contasFixas()));
    }
}
