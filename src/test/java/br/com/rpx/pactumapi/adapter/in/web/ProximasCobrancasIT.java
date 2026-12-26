package br.com.rpx.pactumapi.adapter.in.web;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

/** Cenários da spec proximas_cobrancas, pela API, com hoje = 10/04/2026. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:proximascobrancasit;DB_CLOSE_DELAY=-1")
class ProximasCobrancasIT extends ApoioVencimentoIT {

    /** 10/04/2026 ao meio-dia em São Paulo. */
    private static final Instant HOJE = Instant.parse("2026-04-10T15:00:00Z");

    @BeforeEach
    void fixarHoje() {
        agora = HOJE;
    }

    /** Conta ativa com a data-base informada; a vigência começa no mês da data-base. */
    private static Map<String, Object> cobranca(String dataBase, double valor, String frequencia) {
        Map<String, Object> corpo = conta(null, dataBase.substring(0, 7), null);
        corpo.put("dataBaseCobranca", dataBase);
        corpo.put("valorPadrao", valor);
        corpo.put("frequencia", frequencia);
        return corpo;
    }

    private static Map<String, Object> mensal(String dataBase, double valor) {
        return cobranca(dataBase, valor, "MENSAL");
    }

    private JsonNode consultar(int dias) throws Exception {
        Resposta resposta = executar(get("/api/v1/contas-recorrentes/proximas-cobrancas")
                .param("dias", String.valueOf(dias)));
        assertThat(resposta.status()).as(resposta.corpo().toString()).isEqualTo(200);
        return resposta.corpo();
    }

    private static List<String> campo(JsonNode corpo, String nome) {
        List<String> valores = new ArrayList<>();
        corpo.get("proximasCobrancas").forEach(item -> valores.add(item.get(nome).asText()));
        return valores;
    }

    private static List<String> datas(JsonNode corpo) {
        return campo(corpo, "proximaCobranca");
    }

    private static void totais(JsonNode corpo, int quantidade, String total) {
        assertThat(corpo.path("quantidade").isIntegralNumber()).as(corpo.toString()).isTrue();
        assertThat(corpo.get("quantidade").asInt()).isEqualTo(quantidade);
        assertThat(corpo.path("total").isNumber()).as(corpo.toString()).isTrue();
        assertThat(corpo.get("total").decimalValue()).isEqualByComparingTo(new BigDecimal(total));
    }

    @Test
    void CEN_005_conta_semanal_se_repete_em_30_dias() throws Exception {
        String id = criarConta(cobranca("2026-04-10", 20.00, "SEMANAL"));

        JsonNode corpo = consultar(30);

        assertThat(datas(corpo)).containsExactly(
                "2026-04-10", "2026-04-17", "2026-04-24", "2026-05-01", "2026-05-08");
        assertThat(campo(corpo, "contaRecorrenteId")).containsOnly(id);
        totais(corpo, 5, "100.00");
    }

    @Test
    void CEN_006_conta_mensal_nas_duas_pontas_do_prazo() throws Exception {
        criarConta(mensal("2026-01-10", 50.00));

        JsonNode corpo = consultar(30);

        assertThat(datas(corpo)).containsExactly("2026-04-10", "2026-05-10");
        totais(corpo, 2, "100.00");
    }

    @Test
    void CEN_007_limite_do_prazo_inclui_o_dia_17_e_exclui_o_18() throws Exception {
        criarConta(mensal("2026-04-18", 60.00));
        criarConta(mensal("2026-04-17", 40.00));

        JsonNode corpo = consultar(7);

        assertThat(datas(corpo)).containsExactly("2026-04-17");
        totais(corpo, 1, "40.00");
    }

    @Test
    void CEN_008_cobranca_depois_do_fim_da_vigencia_nao_entra() throws Exception {
        Map<String, Object> dados = mensal("2026-01-05", 70.00);
        String id = criarConta(com(dados, "competenciaFim", "2026-04"));

        JsonNode corpo = consultar(30);

        assertThat(datas(corpo)).isEmpty();
        totais(corpo, 0, "0.00");

        // Controle: sem o fim, a cobrança de 05/05 está dentro do prazo.
        editarConta(id, dados);
        assertThat(datas(consultar(30))).containsExactly("2026-05-05");
    }

    @Test
    void CEN_009_cobranca_no_mes_de_fim_da_vigencia_entra() throws Exception {
        criarConta(com(mensal("2026-01-15", 70.00), "competenciaFim", "2026-04"));

        JsonNode corpo = consultar(7);

        assertThat(datas(corpo)).containsExactly("2026-04-15");
        totais(corpo, 1, "70.00");
    }

    @Test
    void CEN_010_contas_pausadas_e_encerradas_nao_entram() throws Exception {
        String ativa = criarConta(mensal("2026-04-15", 50.00));
        String pausada = criarConta(mensal("2026-04-15", 100.00));
        String encerrada = criarConta(mensal("2026-04-15", 200.00));
        mudarStatusDaConta(pausada, "PAUSADA");
        mudarStatusDaConta(encerrada, "ENCERRADA");

        JsonNode corpo = consultar(7);

        assertThat(campo(corpo, "contaRecorrenteId")).containsExactly(ativa);
        totais(corpo, 1, "50.00");
    }

    @Test
    void CEN_011_cobranca_com_despesa_ja_paga_continua_aparecendo() throws Exception {
        String conta = criarConta(mensal("2026-04-15", 50.00));
        String despesa = gerar(conta, "2026-04").get("id").asText();
        assertThat(mudarStatus(despesa, "PAGA").status()).isEqualTo(200);
        assertThat(listar("2026-04").get(0).get("status").asText()).isEqualTo("PAGA");

        JsonNode corpo = consultar(7);

        assertThat(datas(corpo)).containsExactly("2026-04-15");
        totais(corpo, 1, "50.00");
    }

    @Test
    void CEN_012_total_somado_com_centavos() throws Exception {
        criarConta(mensal("2026-04-16", 120.05));
        criarConta(mensal("2026-04-11", 39.90));
        criarConta(mensal("2026-04-13", 55.10));

        JsonNode corpo = consultar(7);

        assertThat(datas(corpo)).containsExactly("2026-04-11", "2026-04-13", "2026-04-16");
        totais(corpo, 3, "215.05");
    }

    @Test
    void CEN_014_contas_de_outro_usuario_nao_entram() throws Exception {
        String doUsuarioA = criarConta(mensal("2026-04-15", 50.00));
        var sessaoA = sessao;
        sessao = novaSessao();
        String doUsuarioB = criarConta(mensal("2026-04-15", 80.00));
        assertThat(campo(consultar(7), "contaRecorrenteId")).containsExactly(doUsuarioB);
        sessao = sessaoA;

        JsonNode corpo = consultar(7);

        assertThat(campo(corpo, "contaRecorrenteId")).containsExactly(doUsuarioA);
        totais(corpo, 1, "50.00");
    }

    @Test
    void CEN_016_usuario_sem_contas_recebe_lista_vazia_e_zeros() throws Exception {
        JsonNode corpo = consultar(30);

        assertThat(corpo.get("proximasCobrancas").isArray()).isTrue();
        assertThat(corpo.get("proximasCobrancas")).isEmpty();
        totais(corpo, 0, "0.00");
    }

    private void mudarStatusDaConta(String id, String status) throws Exception {
        Resposta resposta = executar(patch("/api/v1/contas-recorrentes/{id}/status", id)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("status", status))));
        assertThat(resposta.status()).as(resposta.corpo().toString()).isEqualTo(200);
    }
}
