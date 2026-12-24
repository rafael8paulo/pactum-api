package br.com.rpx.pactumapi.config.security;

import br.com.rpx.pactumapi.domain.port.out.BuscarUsuarioPorEmailPort;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * O id fica na sessão para não consultar o usuário a cada requisição. É um atributo simples, e
 * não um principal próprio, para que as sessões abertas sobrevivam a deploy e rollback.
 */
@Component
@RequiredArgsConstructor
public class UsuarioAutenticadoResolver {

    static final String ATRIBUTO_USUARIO_ID = "pactum.usuarioId";

    private final BuscarUsuarioPorEmailPort buscarUsuarioPorEmailPort;
    private final HttpServletRequest request;

    /** Chamado a cada login: substitui o id de quem usava a sessão antes. */
    static void registrar(HttpSession session, UUID usuarioId) {
        session.setAttribute(ATRIBUTO_USUARIO_ID, usuarioId);
    }

    public UUID getUsuarioId() {
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute(ATRIBUTO_USUARIO_ID) instanceof UUID usuarioId) {
            return usuarioId;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth.getName();
        UUID usuarioId = buscarUsuarioPorEmailPort.buscarPorEmail(email)
                .orElseThrow(() -> new IllegalStateException("Usuário autenticado não encontrado: " + email))
                .id();
        if (session != null) {
            registrar(session, usuarioId);
        }
        return usuarioId;
    }
}
