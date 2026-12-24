package br.com.rpx.pactumapi.config.security;

import br.com.rpx.pactumapi.application.dto.response.ErrorResponse;
import br.com.rpx.pactumapi.domain.model.Usuario;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Contém força bruta no login e cadastro em massa. Não é um bean de propósito: entra apenas
 * na cadeia do Spring Security.
 */
public class LimiteDeTentativasFilter extends OncePerRequestFilter {

    private static final RequestMatcher LOGIN = new AntPathRequestMatcher("/api/v1/auth/login", "POST");
    private static final RequestMatcher CADASTRO = new AntPathRequestMatcher("/api/v1/auth/cadastro", "POST");

    private final LimitadorDeTentativas limitador;
    private final LimiteDeTentativasProperties limites;
    private final ObjectMapper objectMapper;

    public LimiteDeTentativasFilter(LimitadorDeTentativas limitador,
                                    LimiteDeTentativasProperties limites,
                                    ObjectMapper objectMapper) {
        this.limitador = limitador;
        this.limites = limites;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (LOGIN.matches(request)) {
            limitarLogin(request, response, chain);
            return;
        }
        if (CADASTRO.matches(request)) {
            Duration espera = limitador.registrar("cadastro|" + request.getRemoteAddr(),
                    limites.cadastroPorEndereco(), limites.janelaCadastro());
            if (!espera.isZero()) {
                recusar(request, response, espera);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    /** A tentativa é contada antes da senha ser verificada e devolvida se o login der certo. */
    private void limitarLogin(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String endereco = request.getRemoteAddr();
        String email = Usuario.normalizarEmail(request.getParameter("email"));
        String porEndereco = "login|" + endereco;
        String porEmail = "login|" + endereco + "|" + email;

        Duration espera = limitador.registrar(porEmail, limites.loginPorEmail(), limites.janelaLogin());
        if (espera.isZero()) {
            espera = limitador.registrar(porEndereco, limites.loginPorEndereco(), limites.janelaLogin());
            if (!espera.isZero()) {
                limitador.desfazer(porEmail);
            }
        }
        if (!espera.isZero()) {
            recusar(request, response, espera);
            return;
        }

        chain.doFilter(request, response);

        if (response.getStatus() != HttpStatus.UNAUTHORIZED.value()) {
            limitador.desfazer(porEmail);
            limitador.desfazer(porEndereco);
        }
    }

    private void recusar(HttpServletRequest request, HttpServletResponse response, Duration espera)
            throws IOException {
        long segundos = Math.max(1, espera.toSeconds());
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(segundos));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), new ErrorResponse(LocalDateTime.now(),
                HttpStatus.TOO_MANY_REQUESTS.value(),
                "Muitas tentativas. Aguarde alguns minutos e tente novamente.",
                request.getRequestURI()));
    }
}
