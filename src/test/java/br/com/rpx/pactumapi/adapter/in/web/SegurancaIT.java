package br.com.rpx.pactumapi.adapter.in.web;

import br.com.rpx.pactumapi.adapter.out.persistence.repository.UsuarioJpaRepository;
import br.com.rpx.pactumapi.domain.model.Usuario;
import br.com.rpx.pactumapi.domain.port.out.SalvarUsuarioPort;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:segurancait;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"
})
@AutoConfigureMockMvc
class SegurancaIT {

    private static final String SENHA = "senha-segura";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private SalvarUsuarioPort salvarUsuario;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UsuarioJpaRepository usuarios;

    private record Sessao(Cookie cookie, String cabecalho, String token) {
        MockHttpServletRequestBuilder aplicar(MockHttpServletRequestBuilder request) {
            return request.cookie(cookie).header(cabecalho, token);
        }
    }

    private Sessao obterToken(Cookie cookie) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/v1/auth/csrf");
        if (cookie != null) {
            request.cookie(cookie);
        }
        MvcResult result = mockMvc.perform(request).andExpect(status().isOk()).andReturn();
        var corpo = objectMapper.readTree(result.getResponse().getContentAsString());
        Cookie novo = result.getResponse().getCookie("SESSION");
        return new Sessao(novo != null ? novo : cookie,
                corpo.get("headerName").asText(), corpo.get("token").asText());
    }

    private static RequestPostProcessor endereco(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }

    private MockHttpServletRequestBuilder cadastro(String email, String senha) {
        return post("/api/v1/auth/cadastro").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Ana\",\"email\":\"%s\",\"senha\":\"%s\"}".formatted(email, senha));
    }

    private MockHttpServletRequestBuilder login(String email, String senha) {
        return post("/api/v1/auth/login").with(csrf()).param("email", email).param("senha", senha);
    }

    private Cookie entrar(String email) throws Exception {
        mockMvc.perform(cadastro(email, SENHA)).andExpect(status().isCreated());
        return mockMvc.perform(login(email, SENHA)).andExpect(status().isOk())
                .andReturn().getResponse().getCookie("SESSION");
    }

    // ---- CSRF

    @Test
    void sem_token_nada_e_executado() throws Exception {
        Cookie sessao = entrar("csrf1@seg.com");

        mockMvc.perform(post("/api/v1/contas-recorrentes/gerar").param("competencia", "2026-01").cookie(sessao))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Acesso negado"));
        mockMvc.perform(post("/api/v1/auth/logout").cookie(sessao)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/auth/login").param("email", "csrf1@seg.com").param("senha", SENHA))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/auth/me").cookie(sessao)).andExpect(status().isOk());
    }

    @Test
    void fluxo_com_token_real_de_login_a_logout() throws Exception {
        mockMvc.perform(cadastro("csrf2@seg.com", SENHA)).andExpect(status().isCreated());

        Sessao anonima = obterToken(null);
        MvcResult logado = mockMvc.perform(anonima.aplicar(post("/api/v1/auth/login"))
                        .param("email", "csrf2@seg.com").param("senha", SENHA))
                .andExpect(status().isOk()).andReturn();
        Sessao autenticada = obterToken(logado.getResponse().getCookie("SESSION"));

        mockMvc.perform(autenticada.aplicar(post("/api/v1/despesas"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"descricao":"Luz","valor":10.50,"status":"PENDENTE",
                                 "competencia":"2026-01","categoria":"OUTROS"}
                                """))
                .andExpect(status().isCreated());
        mockMvc.perform(autenticada.aplicar(post("/api/v1/auth/logout"))).andExpect(status().isNoContent());
    }

    // ---- conta

    @Test
    void email_nao_diferencia_maiusculas_nem_espacos() throws Exception {
        mockMvc.perform(cadastro("ana@seg.com", SENHA)).andExpect(status().isCreated());
        mockMvc.perform(cadastro("  Ana@SEG.com ", SENHA)).andExpect(status().isConflict());
        mockMvc.perform(login(" ANA@seg.com", SENHA)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@seg.com"));
    }

    @Test
    void conta_antiga_com_senha_de_6_caracteres_continua_entrando() throws Exception {
        salvarUsuario.salvar(new Usuario(null, "Antiga", "antiga@seg.com", passwordEncoder.encode("123456")));
        mockMvc.perform(login("antiga@seg.com", "123456")).andExpect(status().isOk());
    }

    @Test
    void cadastro_recusa_senha_e_email_fora_do_limite() throws Exception {
        mockMvc.perform(cadastro("curta@seg.com", "1234567")).andExpect(status().isUnprocessableEntity());
        mockMvc.perform(cadastro("longa@seg.com", "é".repeat(37))).andExpect(status().isUnprocessableEntity());
        String email101 = "a".repeat(64) + "@" + "b".repeat(32) + ".com";
        assertThat(email101).hasSize(101);
        mockMvc.perform(cadastro(email101, SENHA)).andExpect(status().isUnprocessableEntity());
        assertThat(usuarios.findByEmail("curta@seg.com")).isEmpty();
    }

    // ---- entradas

    @Test
    void valores_e_parametros_fora_da_faixa_respondem_422() throws Exception {
        Cookie sessao = entrar("faixa@seg.com");

        mockMvc.perform(post("/api/v1/despesas").with(csrf()).cookie(sessao)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"descricao":"X","valor":100000000.00,"status":"PENDENTE",
                                 "competencia":"2026-01","categoria":"OUTROS"}
                                """))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(post("/api/v1/receitas").with(csrf()).cookie(sessao)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"descricao":"X","valor":10.005,"competencia":"2026-01","categoria":"OUTROS"}
                                """))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get("/api/v1/resumo/anual").param("ano", "999999").cookie(sessao))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get("/api/v1/metas-economia/historico").param("ano", "1999").cookie(sessao))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get("/api/v1/contas-recorrentes/proximas-cobrancas").param("dias", "367").cookie(sessao))
                .andExpect(status().isUnprocessableEntity());
    }

    // ---- limites

    @Test
    void sexta_falha_de_login_responde_429_so_para_aquele_endereco() throws Exception {
        mockMvc.perform(cadastro("bloqueio@seg.com", SENHA)).andExpect(status().isCreated());
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(login("bloqueio@seg.com", "errada").with(endereco("10.0.0.1")))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(login("bloqueio@seg.com", SENHA).with(endereco("10.0.0.1")))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
        mockMvc.perform(login("bloqueio@seg.com", SENHA).with(endereco("10.0.0.2")))
                .andExpect(status().isOk());
    }
}
