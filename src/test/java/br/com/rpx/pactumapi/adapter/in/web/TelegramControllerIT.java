package br.com.rpx.pactumapi.adapter.in.web;

import br.com.rpx.pactumapi.domain.port.in.ConectarTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.out.BotTelegramPort;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:telegramwebit;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class TelegramControllerIT {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired ConectarTelegramUseCase conectarUseCase;
    @MockitoBean BotTelegramPort botPort;

    @BeforeEach
    void botDisponivel() {
        when(botPort.disponivel()).thenReturn(true);
        when(botPort.linkDeConexao(anyString())).thenAnswer(i -> "https://t.me/bot?start=" + i.getArgument(0));
    }

    private Cookie entrar() throws Exception {
        String email = UUID.randomUUID() + "@telegram.com";
        mockMvc.perform(post("/api/v1/auth/cadastro").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Usuario\",\"email\":\"%s\",\"senha\":\"senha123\"}".formatted(email)))
                .andExpect(status().isCreated());
        return mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .param("email", email).param("senha", "senha123"))
                .andReturn().getResponse().getCookie("SESSION");
    }

    private void conectar(Cookie sessao, long chatId) throws Exception {
        String corpo = mockMvc.perform(post("/api/v1/telegram/codigos").with(csrf()).cookie(sessao))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expiraEm").exists())
                .andReturn().getResponse().getContentAsString();
        String url = objectMapper.readTree(corpo).get("url").asText();
        assertThat(conectarUseCase.conectar(url.substring(url.indexOf('=') + 1), chatId)).isTrue();
    }

    private void esperarConectado(Cookie sessao, boolean conectado) throws Exception {
        mockMvc.perform(get("/api/v1/telegram/vinculo").cookie(sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponivel").value(true))
                .andExpect(jsonPath("$.conectado").value(conectado));
    }

    @Test
    void sem_sessao_deve_responder_401() throws Exception {
        mockMvc.perform(get("/api/v1/telegram/vinculo")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/telegram/codigos").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/telegram/vinculo").with(csrf())).andExpect(status().isUnauthorized());
    }

    @Test
    void sem_token_csrf_deve_responder_403() throws Exception {
        Cookie sessao = entrar();

        mockMvc.perform(post("/api/v1/telegram/codigos").cookie(sessao)).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/telegram/vinculo").cookie(sessao)).andExpect(status().isForbidden());
    }

    @Test
    void sem_bot_deve_informar_indisponivel_e_responder_503_ao_pedir_codigo() throws Exception {
        Cookie sessao = entrar();
        when(botPort.disponivel()).thenReturn(false);

        mockMvc.perform(get("/api/v1/telegram/vinculo").cookie(sessao))
                .andExpect(jsonPath("$.disponivel").value(false))
                .andExpect(jsonPath("$.conectado").value(false));
        mockMvc.perform(post("/api/v1/telegram/codigos").with(csrf()).cookie(sessao))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void um_usuario_nao_ve_nem_desfaz_o_vinculo_de_outro() throws Exception {
        Cookie a = entrar();
        Cookie b = entrar();
        conectar(a, 1001L);

        esperarConectado(a, true);
        esperarConectado(b, false);
        mockMvc.perform(delete("/api/v1/telegram/vinculo").with(csrf()).cookie(b)).andExpect(status().isNoContent());
        esperarConectado(a, true);
        mockMvc.perform(delete("/api/v1/telegram/vinculo").with(csrf()).cookie(a)).andExpect(status().isNoContent());
        esperarConectado(a, false);
    }
}
