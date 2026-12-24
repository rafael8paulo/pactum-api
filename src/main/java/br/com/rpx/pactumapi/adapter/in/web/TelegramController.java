package br.com.rpx.pactumapi.adapter.in.web;

import br.com.rpx.pactumapi.application.dto.response.LinkTelegramResponse;
import br.com.rpx.pactumapi.application.dto.response.VinculoTelegramResponse;
import br.com.rpx.pactumapi.application.mapper.TelegramMapper;
import br.com.rpx.pactumapi.config.security.UsuarioAutenticadoResolver;
import br.com.rpx.pactumapi.domain.port.in.ConsultarVinculoTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.in.DesconectarTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.in.GerarCodigoTelegramUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/telegram")
@RequiredArgsConstructor
@Tag(name = "Telegram", description = "Conexão da conta com o bot, para os alertas da meta")
public class TelegramController {

    private final ConsultarVinculoTelegramUseCase consultarUseCase;
    private final GerarCodigoTelegramUseCase gerarUseCase;
    private final DesconectarTelegramUseCase desconectarUseCase;
    private final UsuarioAutenticadoResolver usuarioAutenticadoResolver;

    @Operation(summary = "Situação da conexão com o Telegram")
    @GetMapping("/vinculo")
    public ResponseEntity<VinculoTelegramResponse> situacao() {
        return ResponseEntity.ok(TelegramMapper.toResponse(
                consultarUseCase.consultar(usuarioAutenticadoResolver.getUsuarioId())));
    }

    @Operation(summary = "Gerar o link de conexão, de uso único e válido por 10 minutos")
    @PostMapping("/codigos")
    public ResponseEntity<LinkTelegramResponse> gerarCodigo() {
        return ResponseEntity.status(HttpStatus.CREATED).body(TelegramMapper.toResponse(
                gerarUseCase.gerar(usuarioAutenticadoResolver.getUsuarioId())));
    }

    @Operation(summary = "Desconectar o Telegram")
    @DeleteMapping("/vinculo")
    public ResponseEntity<Void> desconectar() {
        desconectarUseCase.desconectar(usuarioAutenticadoResolver.getUsuarioId());
        return ResponseEntity.noContent().build();
    }
}
