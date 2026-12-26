package br.com.rpx.pactumapi.adapter.in.web;

import br.com.rpx.pactumapi.DespesasDeTeste;
import br.com.rpx.pactumapi.adapter.out.persistence.repository.DespesaJpaRepository;
import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.CategoriaReceita;
import br.com.rpx.pactumapi.domain.model.ContaRecorrente;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.FormaPagamento;
import br.com.rpx.pactumapi.domain.model.FrequenciaCobranca;
import br.com.rpx.pactumapi.domain.model.MetaEconomia;
import br.com.rpx.pactumapi.domain.model.Receita;
import br.com.rpx.pactumapi.domain.model.StatusContaRecorrente;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import br.com.rpx.pactumapi.domain.model.TipoFormaPagamento;
import br.com.rpx.pactumapi.domain.port.out.BuscarUsuarioPorEmailPort;
import br.com.rpx.pactumapi.domain.port.out.SalvarContaRecorrentePort;
import br.com.rpx.pactumapi.domain.port.out.SalvarDespesaPort;
import br.com.rpx.pactumapi.domain.port.out.SalvarFormaPagamentoPort;
import br.com.rpx.pactumapi.domain.port.out.SalvarMetaEconomiaPort;
import br.com.rpx.pactumapi.domain.port.out.SalvarReceitaPort;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManagerFactory;
import jakarta.servlet.http.Cookie;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import br.com.rpx.pactumapi.domain.model.AvisoDeVencimentos;
import br.com.rpx.pactumapi.domain.model.VinculoTelegram;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Conta as consultas do Hibernate: o número não pode crescer com o volume de dados. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:desempenhoit;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
class DesempenhoIT {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired EntityManagerFactory emf;
    @Autowired SessionRepository<? extends Session> sessoes;
    @Autowired BuscarUsuarioPorEmailPort usuarios;
    @Autowired SalvarReceitaPort receitas;
    @Autowired SalvarDespesaPort despesas;
    @Autowired SalvarMetaEconomiaPort metas;
    @Autowired SalvarFormaPagamentoPort formas;
    @Autowired SalvarContaRecorrentePort contas;
    @Autowired DespesaJpaRepository despesaRepository;
    @Autowired br.com.rpx.pactumapi.domain.port.out.VinculoTelegramPort vinculos;
    @Autowired br.com.rpx.pactumapi.domain.port.in.ConsultarAlertasDevidosUseCase consultarAlertas;
    @Autowired br.com.rpx.pactumapi.domain.port.in.RegistrarAlertasUseCase registrarAlertas;
    @Autowired br.com.rpx.pactumapi.domain.port.in.DesconectarTelegramUseCase desconectar;
    @Autowired org.springframework.transaction.PlatformTransactionManager transacoes;
    @Autowired java.time.Clock relogio;

    private String email;
    private Cookie sessao;
    private UUID usuarioId;

    @BeforeEach
    void setup() throws Exception {
        email = novoUsuario();
        sessao = login(email, null);
        usuarioId = usuarios.buscarPorEmail(email).orElseThrow().id();
    }

    @Test
    void historico_anual_faz_duas_consultas_e_ignora_outros_usuarios() throws Exception {
        UUID outro = usuarios.buscarPorEmail(novoUsuario()).orElseThrow().id();
        for (int mes = 1; mes <= 11; mes++) {
            receita(YearMonth.of(2025, mes), "100.10", usuarioId);
            receita(YearMonth.of(2025, mes), "0.20", usuarioId);
            despesa(YearMonth.of(2025, mes), "30.05", usuarioId);
        }
        receita(YearMonth.of(2025, 1), "999.00", outro);
        receita(YearMonth.of(2024, 12), "777.00", usuarioId);
        receita(YearMonth.of(2026, 1), "777.00", usuarioId);

        JsonNode anual = consultar("/api/v1/resumo/anual?ano=2025", 2);

        assertThat(anual.get("meses")).hasSize(12);
        assertThat(anual.get("meses").get(0).get("saldo").decimalValue()).isEqualByComparingTo("70.25");
        assertThat(anual.get("meses").get(11).get("saldo").decimalValue()).isEqualByComparingTo("0");
        assertThat(anual.get("totalAnualReceitas").decimalValue()).isEqualByComparingTo("1103.30");
    }

    @Test
    void historico_de_metas_nao_consulta_por_meta() throws Exception {
        metas.salvar(new MetaEconomia(null, YearMonth.of(2025, 1), new BigDecimal("50.00"), usuarioId));
        receita(YearMonth.of(2025, 1), "60.00", usuarioId);
        consultar("/api/v1/metas-economia/historico?ano=2025", 3);

        for (int mes = 2; mes <= 12; mes++) {
            metas.salvar(new MetaEconomia(null, YearMonth.of(2025, mes), new BigDecimal("50.00"), usuarioId));
        }
        consultar("/api/v1/metas-economia/historico?ano=2025", 3);
    }

    @Test
    void resumo_de_contas_nao_consulta_por_forma_de_pagamento() throws Exception {
        conta(forma("A"), YearMonth.of(2026, 1), null);
        conta(null, YearMonth.of(2026, 1), null);
        consultar("/api/v1/contas-recorrentes/resumo", 2);

        for (int i = 0; i < 5; i++) {
            conta(forma("F" + i), YearMonth.of(2026, 1), null);
        }
        JsonNode resumo = consultar("/api/v1/contas-recorrentes/resumo", 2);
        assertThat(resumo.get("porFormaPagamento")).hasSize(7);
    }

    @Test
    void geracao_em_lote_grava_em_blocos_e_nao_duplica() throws Exception {
        ContaRecorrente conta = conta(null, YearMonth.of(2020, 1), YearMonth.of(2024, 12));
        MockHttpServletRequestBuilder gerar = post("/api/v1/contas-recorrentes/{id}/gerar-todos", conta.id());

        // conta, competências geradas e 60 inserts em 2 blocos de até 50 (um só comando preparado)
        long consultas = contar(gerar);
        assertThat(consultas).isLessThanOrEqualTo(4);
        assertThat(geradas(conta.id())).isEqualTo(60);

        assertThat(contar(post("/api/v1/contas-recorrentes/{id}/gerar-todos", conta.id()))).isEqualTo(2);
        assertThat(geradas(conta.id())).isEqualTo(60);
    }

    @Test
    void geracao_mensal_nao_consulta_por_conta_e_nao_duplica() throws Exception {
        for (int i = 0; i < 6; i++) {
            conta(null, YearMonth.of(2026, 1), null);
        }
        assertThat(contar(post("/api/v1/contas-recorrentes/gerar").param("competencia", "2026-03")))
                .isLessThanOrEqualTo(3);
        assertThat(contar(post("/api/v1/contas-recorrentes/gerar").param("competencia", "2026-03"))).isEqualTo(2);
        assertThat(despesaRepository.findByFiltros(YearMonth.of(2026, 3).atDay(1), null, null, usuarioId)).hasSize(6);
    }

    @Test
    void falha_em_uma_despesa_nao_grava_nenhuma() {
        List<Despesa> lote = List.of(
                novaDespesa("valida", YearMonth.of(2026, 1), "1.00", usuarioId),
                novaDespesa("x".repeat(101), YearMonth.of(2026, 2), "1.00", usuarioId));

        assertThatThrownBy(() -> despesas.salvarTodas(lote)).isInstanceOf(RuntimeException.class);

        assertThat(despesaRepository.findByFiltros(YearMonth.of(2026, 1).atDay(1), null, null, usuarioId)).isEmpty();
    }

    @Test
    void sessao_sem_o_id_busca_o_usuario_uma_vez_e_volta_a_guardar() throws Exception {
        removerIdDaSessao(sessoes);

        consultar("/api/v1/resumo/anual?ano=2025", 3);
        consultar("/api/v1/resumo/anual?ano=2025", 2);
    }

    @Test
    void trocar_de_conta_na_mesma_sessao_usa_o_novo_usuario() throws Exception {
        receita(YearMonth.of(2025, 5), "500.00", usuarioId);
        String outroEmail = novoUsuario();

        Cookie mesmaSessao = login(outroEmail, sessao);

        mockMvc.perform(get("/api/v1/resumo").param("competencia", "2025-05").cookie(mesmaSessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalReceitas").value(0));
    }

    @Test
    void onboarding_reflete_os_cadastros_do_proprio_usuario() throws Exception {
        UUID outro = usuarios.buscarPorEmail(novoUsuario()).orElseThrow().id();
        receita(YearMonth.of(2025, 5), "1.00", outro);
        formas.salvar(new FormaPagamento(null, "Alheia", TipoFormaPagamento.CONTA_CORRENTE, null, outro));

        assertThat(consultar("/api/v1/onboarding/status", 3).toString())
                .isEqualTo("{\"formaPagamento\":false,\"renda\":false,\"contasFixas\":false}");

        receita(YearMonth.of(2001, 5), "1.00", usuarioId);
        forma("Minha");
        conta(null, YearMonth.of(2026, 1), null);

        assertThat(consultar("/api/v1/onboarding/status", 3).toString())
                .isEqualTo("{\"formaPagamento\":true,\"renda\":true,\"contasFixas\":true}");
    }

    @Test
    void onboarding_exige_sessao() throws Exception {
        mockMvc.perform(get("/api/v1/onboarding/status")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/resumo/serie?de=2025-01&ate=2025-02")).andExpect(status().isUnauthorized());
    }

    @Test
    void serie_atravessa_o_ano_com_os_mesmos_totais_do_resumo_mensal() throws Exception {
        receita(YearMonth.of(2025, 12), "80.00", usuarioId);
        despesa(YearMonth.of(2025, 12), "30.00", usuarioId);

        JsonNode serie = consultar("/api/v1/resumo/serie?de=2025-11&ate=2026-04", 2);

        assertThat(serie).hasSize(6);
        assertThat(serie.get(0).get("competencia").asText()).isEqualTo("2025-11");
        assertThat(serie.get(5).get("competencia").asText()).isEqualTo("2026-04");
        assertThat(serie.get(0).get("saldo").decimalValue()).isEqualByComparingTo("0");
        assertThat(serie.get(1)).isEqualTo(consultar("/api/v1/resumo?competencia=2025-12", 2));
    }

    @Test
    void serie_recusa_intervalos_invalidos() throws Exception {
        esperarStatus("de=2026-02&ate=2026-01", 422);
        esperarStatus("de=2024-01&ate=2026-01", 422);
        esperarStatus("de=1999-12&ate=2000-01", 422);
        esperarStatus("de=2026-01", 400);
        esperarStatus("de=2026-13&ate=2026-13", 400);
    }

    private void esperarStatus(String query, int esperado) throws Exception {
        mockMvc.perform(get("/api/v1/resumo/serie?" + query).cookie(sessao)).andExpect(status().is(esperado));
    }

    @Test
    void lista_de_despesas_nao_consulta_por_despesa() throws Exception {
        despesa(YearMonth.of(2027, 1), "1.00", usuarioId);
        long comUma = contarLeitura("/api/v1/despesas?competencia=2027-01");

        for (int i = 0; i < 30; i++) {
            despesa(YearMonth.of(2027, 1), "1.00", usuarioId);
        }

        assertThat(contarLeitura("/api/v1/despesas?competencia=2027-01")).isEqualTo(comUma);
    }

    @Test
    void aviso_de_vencimentos_nao_consulta_por_despesa() {
        long comUma = consultasDoAviso(1);
        long comQuarenta = consultasDoAviso(40);

        assertThat(comQuarenta).isEqualTo(comUma);
    }

    private long consultasDoAviso(int quantidade) {
        UUID dono = UUID.randomUUID();
        new TransactionTemplate(transacoes).executeWithoutResult(s -> vinculos.substituir(
                new VinculoTelegram(dono, dono.getLeastSignificantBits(), Instant.now(), null)));
        LocalDate hoje = LocalDate.now(relogio);
        for (int i = 0; i < quantidade; i++) {
            despesas.salvar(new Despesa(null, "Aviso " + i, BigDecimal.ONE, StatusDespesa.PENDENTE,
                    YearMonth.from(hoje), CategoriaDespesa.OUTROS, dono, null, hoje, false));
        }
        Statistics estatisticas = estatisticas();
        AvisoDeVencimentos aviso = consultarAlertas.vencimentosDevidos(dono).orElseThrow();
        registrarAlertas.registrarEnvio(aviso);
        long consultas = estatisticas.getPrepareStatementCount();
        assertThat(aviso.itens()).hasSize(quantidade);
        desconectar.desconectar(dono);
        return consultas;
    }

    private long contarLeitura(String url) throws Exception {
        Statistics estatisticas = estatisticas();
        mockMvc.perform(get(url).cookie(sessao)).andExpect(status().isOk());
        return estatisticas.getPrepareStatementCount();
    }

    private <S extends Session> void removerIdDaSessao(SessionRepository<S> repositorio) {
        S atual = repositorio.findById(new String(Base64.getDecoder().decode(sessao.getValue())));
        assertThat((Object) atual.getAttribute("pactum.usuarioId")).isEqualTo(usuarioId);
        atual.removeAttribute("pactum.usuarioId");
        repositorio.save(atual);
    }

    private JsonNode consultar(String url, long consultasEsperadas) throws Exception {
        Statistics estatisticas = estatisticas();
        String corpo = mockMvc.perform(get(url).cookie(sessao)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(estatisticas.getPrepareStatementCount()).as(url).isEqualTo(consultasEsperadas);
        return objectMapper.readTree(corpo);
    }

    private long contar(MockHttpServletRequestBuilder requisicao) throws Exception {
        Statistics estatisticas = estatisticas();
        mockMvc.perform(requisicao.with(csrf()).cookie(sessao)).andExpect(status().isOk());
        return estatisticas.getPrepareStatementCount();
    }

    private Statistics estatisticas() {
        Statistics estatisticas = emf.unwrap(SessionFactory.class).getStatistics();
        estatisticas.clear();
        return estatisticas;
    }

    private long geradas(UUID contaId) {
        return despesaRepository.findAll().stream().filter(d -> contaId.equals(d.getContaRecorrenteId())).count();
    }

    private String novoUsuario() throws Exception {
        String novo = UUID.randomUUID() + "@desempenho.com";
        mockMvc.perform(post("/api/v1/auth/cadastro").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Teste\",\"email\":\"%s\",\"senha\":\"senha123\"}".formatted(novo)))
                .andExpect(status().isCreated());
        return novo;
    }

    private Cookie login(String usuario, Cookie anterior) throws Exception {
        MockHttpServletRequestBuilder requisicao = post("/api/v1/auth/login").with(csrf())
                .param("email", usuario).param("senha", "senha123");
        if (anterior != null) {
            requisicao.cookie(anterior);
        }
        Cookie nova = mockMvc.perform(requisicao).andExpect(status().isOk())
                .andReturn().getResponse().getCookie("SESSION");
        return nova != null ? nova : anterior;
    }

    private void receita(YearMonth mes, String valor, UUID dono) {
        receitas.salvar(new Receita(null, "Receita", new BigDecimal(valor), mes, CategoriaReceita.SALARIO, dono));
    }

    private void despesa(YearMonth mes, String valor, UUID dono) {
        despesas.salvar(novaDespesa("Despesa", mes, valor, dono));
    }

    private Despesa novaDespesa(String descricao, YearMonth mes, String valor, UUID dono) {
        return DespesasDeTeste.despesa(null, descricao, new BigDecimal(valor), StatusDespesa.PENDENTE, mes,
                CategoriaDespesa.OUTROS, dono, null);
    }

    private UUID forma(String nome) {
        return formas.salvar(new FormaPagamento(null, nome, TipoFormaPagamento.CONTA_CORRENTE, null, usuarioId)).id();
    }

    private ContaRecorrente conta(UUID formaId, YearMonth inicio, YearMonth fim) {
        return contas.salvar(new ContaRecorrente(null, "Conta", new BigDecimal("10.00"), CategoriaDespesa.LAZER, null,
                inicio, fim, StatusContaRecorrente.ATIVA, usuarioId, FrequenciaCobranca.MENSAL, formaId,
                inicio.atDay(1)));
    }
}
