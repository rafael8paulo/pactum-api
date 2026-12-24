package br.com.rpx.pactumapi.adapter.in.web;

import br.com.rpx.pactumapi.domain.exception.RegraDeNegocioException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    @RestController
    static class StubController {
        record StubRequest(@NotBlank String nome) {}

        @GetMapping("/numero")
        ResponseEntity<Void> numero(@RequestParam int valor) {
            return ResponseEntity.ok().build();
        }

        @GetMapping("/falha")
        ResponseEntity<Void> falha(@RequestParam String tipo) {
            throw switch (tipo) {
                case "conflito" -> new DataIntegrityViolationException("constraint usuarios_email_key");
                case "regra" -> new RegraDeNegocioException("Vigência inválida");
                default -> new IllegalArgumentException("br.com.interno.Classe");
            };
        }

        @PostMapping("/stub")
        ResponseEntity<Void> create(@Valid @RequestBody StubRequest req) {
            return ResponseEntity.ok().build();
        }
    }

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new StubController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void deve_retornar422_quando_payload_invalido() throws Exception {
        mockMvc.perform(post("/stub")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.path").value("/stub"));
    }

    @Test
    void deve_retornar422_com_campo_de_erro_quando_campo_ausente() throws Exception {
        mockMvc.perform(post("/stub")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("nome")));
    }

    @Test
    void json_malformado_responde_400_sem_detalhes() throws Exception {
        mockMvc.perform(post("/stub").contentType(MediaType.APPLICATION_JSON).content("{nome"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Requisição inválida"));
    }

    @Test
    void metodo_e_tipo_de_conteudo_errados_respondem_405_e_415() throws Exception {
        mockMvc.perform(get("/stub")).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(post("/stub").contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void parametro_de_tipo_errado_cita_so_o_nome() throws Exception {
        mockMvc.perform(get("/numero").param("valor", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parâmetro inválido: valor"));
    }

    @Test
    void conflito_regra_e_argumento_invalido() throws Exception {
        mockMvc.perform(get("/falha").param("tipo", "conflito"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Conflito com os dados existentes"));
        mockMvc.perform(get("/falha").param("tipo", "regra"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Vigência inválida"));
        mockMvc.perform(get("/falha").param("tipo", "outro"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Dados inválidos"));
    }
}
