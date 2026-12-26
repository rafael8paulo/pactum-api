package br.com.rpx.pactumapi.adapter.in.web;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cenários da spec vencimento-de-despesas e contrato do design.md, pela API. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:vencimentoit;DB_CLOSE_DELAY=-1")
class VencimentoDespesaIT extends ApoioVencimentoIT {

    private static final String FORA_DO_INTERVALO = "O vencimento deve estar entre 01/01/2000 e 31/12/2100";

    private static void vencimento(JsonNode despesa, String data, boolean automatico) {
        assertThat(despesa.get("dataVencimento").asText()).isEqualTo(data);
        assertThat(despesa.get("vencimentoAutomatico").asBoolean()).isEqualTo(automatico);
    }

    @Test
    void criacao_sem_data_usa_o_quinto_dia_util() throws Exception {
        vencimento(criada(despesa("Omitida", "2027-01")), "2027-01-08", true);
        vencimento(criada(com(despesa("Nula", "2027-01"), "dataVencimento", null)), "2027-01-08", true);
        assertThat(listar("2027-01")).allSatisfy(d -> vencimento(d, "2027-01-08", true));
    }

    @Test
    void criacao_com_data_grava_a_informada() throws Exception {
        JsonNode criada = criada(com(despesa("Escolhida", "2027-03"), "dataVencimento", "2027-04-10"));

        vencimento(criada, "2027-04-10", false);
        vencimento(listar("2027-03").get(0), "2027-04-10", false);
    }

    @ParameterizedTest
    @ValueSource(strings = {"2000-01-01", "2100-12-31"})
    void os_limites_do_intervalo_sao_aceitos(String data) throws Exception {
        vencimento(criada(com(despesa("Limite", "2027-03"), "dataVencimento", data)), data, false);
    }

    @ParameterizedTest
    @ValueSource(strings = {"1999-12-31", "2101-01-01"})
    void data_fora_do_intervalo_e_422_e_nada_e_gravado(String data) throws Exception {
        Resposta criacao = cadastrar(com(despesa("Fora", "2027-03"), "dataVencimento", data));
        assertThat(criacao.status()).isEqualTo(422);
        assertThat(criacao.mensagem()).isEqualTo(FORA_DO_INTERVALO);
        assertThat(listar("2027-03")).isEmpty();

        String id = criada(despesa("Existente", "2027-01")).get("id").asText();
        Resposta edicao = editar(id, com(despesa("Alterada", "2027-01"), "dataVencimento", data));
        assertThat(edicao.status()).isEqualTo(422);
        assertThat(edicao.mensagem()).isEqualTo(FORA_DO_INTERVALO);
        JsonNode gravada = listar("2027-01").get(0);
        assertThat(gravada.get("descricao").asText()).isEqualTo("Existente");
        vencimento(gravada, "2027-01-08", true);
    }

    @ParameterizedTest
    @ValueSource(strings = {"2027-02-30", "30/01/2027", "amanha", ""})
    void data_inexistente_ou_mal_formada_e_400_e_nada_e_gravado(String data) throws Exception {
        Resposta criacao = cadastrar(com(despesa("Ruim", "2027-02"), "dataVencimento", data));
        assertThat(criacao.status()).isEqualTo(400);
        assertThat(criacao.mensagem()).isEqualTo("Requisição inválida");
        assertThat(listar("2027-02")).isEmpty();

        String id = criada(despesa("Existente", "2027-01")).get("id").asText();
        assertThat(editar(id, com(despesa("Alterada", "2027-01"), "dataVencimento", data)).status()).isEqualTo(400);
        assertThat(listar("2027-01").get(0).get("descricao").asText()).isEqualTo("Existente");
    }

    @ParameterizedTest
    @CsvSource({"2027-01,2027-01-08", "2027-02,2027-02-05", "2025-03,2025-03-11", "2027-04,2027-04-07",
            "2027-05,2027-05-07", "2026-06,2026-06-08"})
    void padrao_e_o_quinto_dia_util(String competencia, String esperado) throws Exception {
        Resposta resposta = padrao(competencia, null);

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.corpo().get("competencia").asText()).isEqualTo(competencia);
        assertThat(resposta.corpo().get("dataVencimento").asText()).isEqualTo(esperado);
    }

    @Test
    void padrao_recusa_parametros_invalidos_e_conta_que_nao_e_do_usuario() throws Exception {
        Resposta ausente = padrao(null, null);
        assertThat(ausente.status()).isEqualTo(400);
        assertThat(ausente.mensagem()).isEqualTo("Parâmetro obrigatório ausente: competencia");

        Resposta invalida = padrao("2027-13", null);
        assertThat(invalida.status()).isEqualTo(400);
        assertThat(invalida.mensagem()).isEqualTo("Parâmetro inválido: competencia");

        assertThat(padrao("2027-01", UUID.randomUUID().toString()).status()).isEqualTo(404);

        String contaAlheia = criarConta(conta(10, "2027-01", "2027-01"));
        sessao = novaSessao();
        assertThat(padrao("2027-01", contaAlheia).status()).isEqualTo(404);
    }

    @Test
    void sem_sessao_e_401_e_sem_csrf_e_recusado() throws Exception {
        mockMvc.perform(get("/api/v1/despesas/vencimento-padrao").param("competencia", "2027-01"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/despesas").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(despesa("Anônima", "2027-01"))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/despesas").cookie(sessao).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(despesa("Sem token", "2027-01"))))
                .andExpect(status().isForbidden());
        assertThat(listar("2027-01")).isEmpty();
    }

    @Test
    void despesa_de_outro_usuario_e_404_e_nao_muda() throws Exception {
        var dono = sessao;
        String id = criada(despesa("Do dono", "2027-01")).get("id").asText();

        sessao = novaSessao();
        assertThat(editar(id, com(despesa("Invadida", "2027-01"), "dataVencimento", "2027-01-20")).status())
                .isEqualTo(404);
        assertThat(mudarStatus(id, "PAGA").status()).isEqualTo(404);
        assertThat(listar("2027-01")).isEmpty();

        sessao = dono;
        JsonNode gravada = listar("2027-01").get(0);
        assertThat(gravada.get("status").asText()).isEqualTo("PENDENTE");
        vencimento(gravada, "2027-01-08", true);
    }

    @Test
    void data_automatica_acompanha_a_competencia() throws Exception {
        String id = criada(despesa("Automática", "2027-01")).get("id").asText();

        Resposta editada = editar(id, despesa("Automática", "2027-02"));

        assertThat(editada.status()).isEqualTo(200);
        vencimento(editada.corpo(), "2027-02-05", true);
        vencimento(listar("2027-02").get(0), "2027-02-05", true);
    }

    @Test
    void data_escolhida_e_preservada_na_troca_de_competencia() throws Exception {
        String id = criada(com(despesa("Escolhida", "2027-01"), "dataVencimento", "2027-01-20"))
                .get("id").asText();

        vencimento(editar(id, despesa("Escolhida", "2027-02")).corpo(), "2027-01-20", false);
        vencimento(listar("2027-02").get(0), "2027-01-20", false);
    }

    @Test
    void data_informada_igual_ao_padrao_conta_como_escolhida() throws Exception {
        String id = criada(com(despesa("Igual", "2027-01"), "dataVencimento", "2027-01-08")).get("id").asText();

        vencimento(editar(id, despesa("Igual", "2027-02")).corpo(), "2027-01-08", false);
    }

    @Test
    void edicao_sem_data_no_mesmo_mes_mantem_a_data_e_com_data_grava_a_enviada() throws Exception {
        String id = criada(despesa("Editada", "2027-01")).get("id").asText();

        vencimento(editar(id, com(despesa("Outro nome", "2027-01"), "dataVencimento", null)).corpo(),
                "2027-01-08", true);
        vencimento(editar(id, com(despesa("Outro nome", "2027-01"), "dataVencimento", "2027-01-25")).corpo(),
                "2027-01-25", false);
        vencimento(editar(id, despesa("Outro nome", "2027-01")).corpo(), "2027-01-25", false);
    }

    @Test
    void mudar_o_status_nao_muda_o_vencimento() throws Exception {
        String automatica = criada(despesa("Automática", "2027-01")).get("id").asText();
        String escolhida = criada(com(despesa("Escolhida", "2027-01"), "dataVencimento", "2027-01-20"))
                .get("id").asText();

        vencimento(mudarStatus(automatica, "PAGA").corpo(), "2027-01-08", true);
        vencimento(mudarStatus(escolhida, "PAGA").corpo(), "2027-01-20", false);
    }

    @Test
    void pendente_atrasada_aparece_como_vencida_sem_mudar_o_status() throws Exception {
        JsonNode criada = criada(despesa("Atrasada", "2027-01"));

        assertThat(criada.get("vencida").asBoolean()).isTrue();
        JsonNode listada = listar("2027-01").get(0);
        assertThat(listada.get("vencida").asBoolean()).isTrue();
        assertThat(listada.get("status").asText()).isEqualTo("PENDENTE");
    }

    @Test
    void vencida_so_depois_da_meia_noite_de_sao_paulo() throws Exception {
        criada(despesa("Vence dia 8", "2027-01"));

        agora = Instant.parse("2027-01-09T02:30:00Z"); // 08/01 23:30 em São Paulo, já dia 9 em UTC
        assertThat(listar("2027-01").get(0).get("vencida").asBoolean()).isFalse();

        agora = Instant.parse("2027-01-09T03:00:00Z");
        assertThat(listar("2027-01").get(0).get("vencida").asBoolean()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"PAGA", "AGENDADA"})
    void paga_ou_agendada_com_data_passada_nao_e_vencida(String status) throws Exception {
        JsonNode criada = criada(com(despesa("Passada", "2027-01"), "status", status));

        assertThat(criada.get("vencida").asBoolean()).isFalse();
        assertThat(listar("2027-01").get(0).get("vencida").asBoolean()).isFalse();
    }

    @Test
    void lista_vem_por_vencimento_e_descricao_sem_mudar_o_total() throws Exception {
        for (String[] item : new String[][] {{"Zeta", "2027-01-20"}, {"Beta", "2027-01-10"},
                {"Dia oito", "2027-01-08"}, {"Alfa", "2027-01-10"}}) {
            criada(com(despesa(item[0], "2027-01"), "dataVencimento", item[1]));
        }

        List<JsonNode> itens = listar("2027-01");

        assertThat(itens).extracting(d -> d.get("descricao").asText())
                .containsExactly("Dia oito", "Alfa", "Beta", "Zeta");
        JsonNode corpo = executar(get("/api/v1/despesas").param("competencia", "2027-01")).corpo();
        assertThat(corpo.get("total").decimalValue()).isEqualByComparingTo("400.00");
    }
}
