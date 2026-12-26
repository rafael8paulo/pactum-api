package br.com.rpx.pactumapi.adapter.in.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Sessão real, relógio controlado e atalhos HTTP para os testes de vencimento. */
@AutoConfigureMockMvc
@Import(ApoioVencimentoIT.RelogioDeTeste.class)
abstract class ApoioVencimentoIT {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    /** 09/01/2027 ao meio-dia em São Paulo. */
    static final Instant DIA_9 = Instant.parse("2027-01-09T15:00:00Z");
    static Instant agora = DIA_9;

    @TestConfiguration
    static class RelogioDeTeste {
        @Bean
        @Primary
        Clock relogio() {
            return new Clock() {
                @Override public ZoneId getZone() { return FUSO; }
                @Override public Clock withZone(ZoneId zone) { return this; }
                @Override public Instant instant() { return agora; }
            };
        }
    }

    record Resposta(int status, JsonNode corpo) {
        String mensagem() { return corpo.path("message").asText(); }
    }

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper json;

    Cookie sessao;

    @BeforeEach
    void entrar() throws Exception {
        agora = DIA_9;
        sessao = novaSessao();
    }

    Cookie novaSessao() throws Exception {
        String email = UUID.randomUUID() + "@vencimento.com";
        mockMvc.perform(post("/api/v1/auth/cadastro").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Teste\",\"email\":\"%s\",\"senha\":\"senha123\"}".formatted(email)));
        return mockMvc.perform(post("/api/v1/auth/login").with(csrf()).param("email", email).param("senha", "senha123"))
                .andReturn().getResponse().getCookie("SESSION");
    }

    Resposta executar(MockHttpServletRequestBuilder requisicao) throws Exception {
        var resposta = mockMvc.perform(requisicao.cookie(sessao)).andReturn().getResponse();
        String corpo = resposta.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        return new Resposta(resposta.getStatus(), corpo.isBlank() ? json.createObjectNode() : json.readTree(corpo));
    }

    private Resposta enviar(MockHttpServletRequestBuilder requisicao, Object corpo) throws Exception {
        return executar(requisicao.with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(corpo)));
    }

    static Map<String, Object> despesa(String descricao, String competencia) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("descricao", descricao);
        corpo.put("valor", 100.00);
        corpo.put("status", "PENDENTE");
        corpo.put("competencia", competencia);
        corpo.put("categoria", "OUTROS");
        return corpo;
    }

    static Map<String, Object> com(Map<String, Object> corpo, String campo, Object valor) {
        Map<String, Object> copia = new LinkedHashMap<>(corpo);
        copia.put(campo, valor);
        return copia;
    }

    Resposta cadastrar(Map<String, Object> corpo) throws Exception {
        return enviar(post("/api/v1/despesas"), corpo);
    }

    JsonNode criada(Map<String, Object> corpo) throws Exception {
        Resposta resposta = cadastrar(corpo);
        assertThat(resposta.status()).as(resposta.corpo().toString()).isEqualTo(201);
        return resposta.corpo();
    }

    Resposta editar(String id, Map<String, Object> corpo) throws Exception {
        return enviar(put("/api/v1/despesas/{id}", id), corpo);
    }

    Resposta mudarStatus(String id, String status) throws Exception {
        return enviar(patch("/api/v1/despesas/{id}/status", id), Map.of("status", status));
    }

    List<JsonNode> listar(String competencia) throws Exception {
        List<JsonNode> itens = new ArrayList<>();
        executar(get("/api/v1/despesas").param("competencia", competencia)).corpo().get("despesas")
                .forEach(itens::add);
        return itens;
    }

    Resposta padrao(String competencia, String contaId) throws Exception {
        var requisicao = get("/api/v1/despesas/vencimento-padrao");
        if (competencia != null) {
            requisicao.param("competencia", competencia);
        }
        if (contaId != null) {
            requisicao.param("contaRecorrenteId", contaId);
        }
        return executar(requisicao);
    }

    static Map<String, Object> conta(Integer dia, String inicio, String fim) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("descricao", "Conta " + UUID.randomUUID());
        corpo.put("valorPadrao", 100.00);
        corpo.put("categoria", "OUTROS");
        corpo.put("diaVencimento", dia);
        corpo.put("competenciaInicio", inicio);
        corpo.put("competenciaFim", fim);
        corpo.put("dataBaseCobranca", inicio + "-05");
        return corpo;
    }

    String criarConta(Map<String, Object> corpo) throws Exception {
        Resposta resposta = enviar(post("/api/v1/contas-recorrentes"), corpo);
        assertThat(resposta.status()).as(resposta.corpo().toString()).isEqualTo(201);
        return resposta.corpo().get("id").asText();
    }

    void editarConta(String id, Map<String, Object> corpo) throws Exception {
        assertThat(enviar(put("/api/v1/contas-recorrentes/{id}", id), corpo).status()).isEqualTo(200);
    }

    /** Geração mensal; devolve a despesa da conta naquele mês. */
    JsonNode gerar(String contaId, String competencia) throws Exception {
        Resposta resposta = executar(post("/api/v1/contas-recorrentes/gerar").with(csrf())
                .param("competencia", competencia));
        assertThat(resposta.status()).isEqualTo(200);
        return listar(competencia).stream()
                .filter(d -> contaId.equals(d.get("contaRecorrenteId").asText()))
                .findFirst().orElseThrow();
    }
}
