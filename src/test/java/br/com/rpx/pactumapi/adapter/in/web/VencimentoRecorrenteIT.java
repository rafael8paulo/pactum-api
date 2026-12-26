package br.com.rpx.pactumapi.adapter.in.web;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Vencimento das despesas de conta recorrente, pela API. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:vencimentorecit;DB_CLOSE_DELAY=-1")
class VencimentoRecorrenteIT extends ApoioVencimentoIT {

    private static String data(JsonNode despesa) {
        return despesa.get("dataVencimento").asText();
    }

    @ParameterizedTest
    @CsvSource({
            "10,2027-04,2027-04-10", // sábado
            "31,2027-04,2027-04-30",
            "31,2027-02,2027-02-28",
            "30,2028-02,2028-02-29",
            ",2027-02,2027-02-05"
    })
    void geracao_mensal_usa_o_dia_da_conta_ou_o_padrao(Integer dia, String competencia, String esperado)
            throws Exception {
        String conta = criarConta(conta(dia, competencia, competencia));

        JsonNode gerada = gerar(conta, competencia);

        assertThat(data(gerada)).isEqualTo(esperado);
        assertThat(gerada.get("vencimentoAutomatico").asBoolean()).isTrue();
        assertThat(padrao(competencia, conta).corpo().get("dataVencimento").asText()).isEqualTo(esperado);
    }

    @Test
    void geracao_em_lote_da_a_cada_mes_o_seu_vencimento() throws Exception {
        String conta = criarConta(conta(31, "2027-01", "2027-04"));

        Resposta resposta = executar(post("/api/v1/contas-recorrentes/{id}/gerar-todos", conta).with(csrf()));

        assertThat(resposta.status()).isEqualTo(200);
        List<String> naResposta = new ArrayList<>();
        resposta.corpo().get("despesas").forEach(d -> naResposta.add(data(d)));
        assertThat(naResposta).containsExactlyInAnyOrder("2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30");
        assertThat(data(listar("2027-02").get(0))).isEqualTo("2027-02-28");
    }

    @Test
    void mudar_o_dia_da_conta_nao_altera_as_despesas_ja_geradas() throws Exception {
        Map<String, Object> dados = conta(10, "2027-04", "2027-04");
        String conta = criarConta(dados);
        gerar(conta, "2027-04");

        editarConta(conta, com(dados, "diaVencimento", 15));

        assertThat(data(listar("2027-04").get(0))).isEqualTo("2027-04-10");
    }

    @Test
    void recorrente_automatica_acompanha_a_competencia_com_o_dia_atual_da_conta() throws Exception {
        Map<String, Object> dados = conta(10, "2027-04", "2027-04");
        String conta = criarConta(dados);
        String id = gerar(conta, "2027-04").get("id").asText();

        Resposta maio = editar(id, despesa("Recorrente", "2027-05"));
        assertThat(data(maio.corpo())).isEqualTo("2027-05-10");

        editarConta(conta, com(dados, "diaVencimento", 15));
        assertThat(data(listar("2027-05").get(0))).isEqualTo("2027-05-10");

        Resposta junho = editar(id, despesa("Recorrente", "2027-06"));
        assertThat(data(junho.corpo())).isEqualTo("2027-06-15");
        assertThat(junho.corpo().get("vencimentoAutomatico").asBoolean()).isTrue();
    }

    @Test
    void dia_da_conta_mudado_depois_da_geracao_vale_na_troca_de_mes() throws Exception {
        Map<String, Object> dados = conta(10, "2027-04", "2027-04");
        String conta = criarConta(dados);
        String id = gerar(conta, "2027-04").get("id").asText();
        editarConta(conta, com(dados, "diaVencimento", 15));

        assertThat(data(editar(id, despesa("Recorrente", "2027-05")).corpo())).isEqualTo("2027-05-15");
    }

    @Test
    void mover_para_mes_ja_lancado_e_409_e_a_data_nao_muda() throws Exception {
        String conta = criarConta(conta(10, "2027-04", "2027-05"));
        String abril = gerar(conta, "2027-04").get("id").asText();
        gerar(conta, "2027-05");

        assertThat(editar(abril, despesa("Recorrente", "2027-05")).status()).isEqualTo(409);

        assertThat(data(listar("2027-04").get(0))).isEqualTo("2027-04-10");
    }
}
