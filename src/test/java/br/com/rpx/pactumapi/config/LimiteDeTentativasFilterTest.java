package br.com.rpx.pactumapi.config;

import br.com.rpx.pactumapi.config.security.LimitadorDeTentativas;
import br.com.rpx.pactumapi.config.security.LimiteDeTentativasFilter;
import br.com.rpx.pactumapi.config.security.LimiteDeTentativasProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class LimiteDeTentativasFilterTest {

    private static final class RelogioAjustavel extends Clock {
        private Instant agora = Instant.parse("2026-01-01T12:00:00Z");

        void avancar(Duration d) {
            agora = agora.plus(d);
        }

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return agora; }
    }

    private final RelogioAjustavel relogio = new RelogioAjustavel();
    private final LimiteDeTentativasFilter filtro = new LimiteDeTentativasFilter(
            new LimitadorDeTentativas(relogio),
            new LimiteDeTentativasProperties(5, 20, Duration.ofMinutes(15), 5, Duration.ofHours(1)),
            new ObjectMapper().registerModule(new JavaTimeModule()));

    private MockHttpServletResponse enviar(String caminho, String email, String ip, int statusDoLogin)
            throws Exception {
        var request = new MockHttpServletRequest("POST", caminho);
        request.setServletPath(caminho);
        request.setRemoteAddr(ip);
        request.setParameter("email", email);
        var response = new MockHttpServletResponse();
        filtro.doFilter(request, response, new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                ((jakarta.servlet.http.HttpServletResponse) res).setStatus(statusDoLogin);
            }
        });
        return response;
    }

    private int login(String email, String ip, int statusDoLogin) throws Exception {
        return enviar("/api/v1/auth/login", email, ip, statusDoLogin).getStatus();
    }

    @Test
    void bloqueia_na_sexta_falha_e_libera_depois_da_janela() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(login("a@x.com", "1.1.1.1", 401)).isEqualTo(401);
        }
        var bloqueada = enviar("/api/v1/auth/login", " A@X.com ", "1.1.1.1", 200);
        assertThat(bloqueada.getStatus()).isEqualTo(429);
        assertThat(bloqueada.getHeader("Retry-After")).isEqualTo("900");

        relogio.avancar(Duration.ofMinutes(15));
        assertThat(login("a@x.com", "1.1.1.1", 200)).isEqualTo(200);
    }

    @Test
    void logins_certos_nao_contam() throws Exception {
        for (int i = 0; i < 30; i++) {
            assertThat(login("a@x.com", "1.1.1.1", 200)).isEqualTo(200);
        }
    }

    @Test
    void endereco_e_bloqueado_apos_20_falhas_em_contas_diferentes() throws Exception {
        for (int i = 0; i < 20; i++) {
            assertThat(login("u" + i + "@x.com", "2.2.2.2", 401)).isEqualTo(401);
        }
        assertThat(login("outro@x.com", "2.2.2.2", 200)).isEqualTo(429);
        assertThat(login("outro@x.com", "3.3.3.3", 200)).isEqualTo(200);
    }

    @Test
    void sexto_cadastro_na_hora_e_recusado() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(enviar("/api/v1/auth/cadastro", null, "4.4.4.4", 201).getStatus()).isEqualTo(201);
        }
        assertThat(enviar("/api/v1/auth/cadastro", null, "4.4.4.4", 201).getStatus()).isEqualTo(429);
    }
}
