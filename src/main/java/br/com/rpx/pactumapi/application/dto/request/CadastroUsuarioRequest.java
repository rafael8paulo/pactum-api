package br.com.rpx.pactumapi.application.dto.request;

import br.com.rpx.pactumapi.application.dto.request.validacao.MaximoDeBytes;
import br.com.rpx.pactumapi.domain.model.Usuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CadastroUsuarioRequest(
        @NotBlank @Size(max = 100) String nome,
        @NotBlank @Email @Size(max = 100) String email,
        @NotBlank @Size(min = 8) @MaximoDeBytes(72) String senha
) {
    // normaliza antes da validação, para que espaços nas pontas não reprovem o @Email
    public CadastroUsuarioRequest {
        email = Usuario.normalizarEmail(email);
    }
}
