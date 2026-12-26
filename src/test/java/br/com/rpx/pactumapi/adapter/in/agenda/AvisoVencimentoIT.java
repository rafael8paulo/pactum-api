package br.com.rpx.pactumapi.adapter.in.agenda;

import br.com.rpx.pactumapi.adapter.out.persistence.repository.AlertaVencimentoJpaRepository;
import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.CategoriaReceita;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.MetaEconomia;
import br.com.rpx.pactumapi.domain.model.Receita;
import br.com.rpx.pactumapi.domain.model.ResultadoEnvio;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import br.com.rpx.pactumapi.domain.model.VinculoTelegram;
import br.com.rpx.pactumapi.domain.port.in.CadastrarDespesaUseCase;
import br.com.rpx.pactumapi.domain.port.in.ConsultarAlertasDevidosUseCase;
import br.com.rpx.pactumapi.domain.port.in.ConsultarVinculoTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.in.DesconectarTelegramUseCase;
import br.com.rpx.pactumapi.domain.port.in.EditarDespesaUseCase;
import br.com.rpx.pactumapi.domain.port.in.RegistrarAlertasUseCase;
import br.com.rpx.pactumapi.domain.port.in.RemoverDespesaUseCase;
import br.com.rpx.pactumapi.domain.port.out.SalvarMetaEconomiaPort;
import br.com.rpx.pactumapi.domain.port.out.SalvarReceitaPort;
import br.com.rpx.pactumapi.domain.port.out.VinculoTelegramPort;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Cenários da spec alertas-de-vencimento: casos de uso e banco reais, só o Telegram é simulado. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:avisovencimentoit;DB_CLOSE_DELAY=-1")
class AvisoVencimentoIT {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final AtomicLong CHATS = new AtomicLong(9000);
    private static Instant agora;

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

    @Autowired ConsultarAlertasDevidosUseCase consultar;
    @Autowired RegistrarAlertasUseCase registrar;
    @Autowired DesconectarTelegramUseCase desconectar;
    @Autowired ConsultarVinculoTelegramUseCase vinculo;
    @Autowired VinculoTelegramPort vinculos;
    @Autowired CadastrarDespesaUseCase cadastrar;
    @Autowired EditarDespesaUseCase editar;
    @Autowired RemoverDespesaUseCase remover;
    @Autowired SalvarMetaEconomiaPort salvarMeta;
    @Autowired SalvarReceitaPort salvarReceita;
    @Autowired AlertaVencimentoJpaRepository avisados;
    @Autowired PlatformTransactionManager transacoes;

    private record Mensagem(long chat, String texto) {}

    private final List<Mensagem> enviadas = new ArrayList<>();
    private final Map<UUID, Long> usuarios = new LinkedHashMap<>();
    private Function<String, ResultadoEnvio> resposta;
    private AlertasDeMetaAgendador agendador;

    @BeforeEach
    void preparar() {
        dia("2027-01-08");
        consultar.pendentesDeVerificacao().forEach(v -> desconectar.desconectar(v.usuarioId()));
        resposta = texto -> ResultadoEnvio.ENVIADO;
        agendador = new AlertasDeMetaAgendador(consultar, registrar, desconectar, (chat, texto) -> {
            // o NumberFormat usa espaço não separável depois de R$
            String legivel = texto.replace('\u00a0', ' ').replace('\u202f', ' ');
            enviadas.add(new Mensagem(chat, legivel));
            return resposta.apply(legivel);
        });
    }

    @AfterEach
    void limpar() {
        usuarios.keySet().forEach(desconectar::desconectar);
    }

    private static void dia(String data) {
        agora = Instant.parse(data + "T13:00:00Z");
    }

    private UUID conectado() {
        UUID usuario = UUID.randomUUID();
        long chat = CHATS.incrementAndGet();
        new TransactionTemplate(transacoes).executeWithoutResult(status ->
                vinculos.substituir(new VinculoTelegram(usuario, chat, agora.minusSeconds(3600), null)));
        usuarios.put(usuario, chat);
        return usuario;
    }

    private Despesa despesa(UUID usuario, String descricao, String valor, StatusDespesa status, String vence) {
        LocalDate data = LocalDate.parse(vence);
        return cadastrar.cadastrar(new Despesa(null, descricao, new BigDecimal(valor), status, YearMonth.from(data),
                CategoriaDespesa.OUTROS, null, null, data, false), usuario);
    }

    private Despesa pendente(UUID usuario, String descricao, String vence) {
        return despesa(usuario, descricao, "100.00", StatusDespesa.PENDENTE, vence);
    }

    private List<String> mensagens(UUID usuario) {
        long chat = usuarios.get(usuario);
        return enviadas.stream().filter(m -> m.chat() == chat).map(Mensagem::texto).toList();
    }

    private void proximaHora() {
        agora = agora.plusSeconds(3600);
        agendador.verificar();
    }

    /** Refaz a verificação de um usuário no mesmo dia, como ao zerar ultima_verificacao. */
    private void reconectarEVerificar(UUID usuario) {
        new TransactionTemplate(transacoes).executeWithoutResult(status -> vinculos.substituir(
                new VinculoTelegram(usuario, usuarios.get(usuario), agora.minusSeconds(3600), null)));
        agendador.verificar();
    }

    @Test
    void avisa_tres_dias_antes_na_vespera_no_dia_e_no_dia_seguinte_e_depois_para() {
        UUID usuario = conectado();
        pendente(usuario, "Aluguel", "2027-01-08");

        for (String data : List.of("2027-01-04", "2027-01-05", "2027-01-06", "2027-01-07", "2027-01-08",
                "2027-01-09", "2027-01-10", "2027-01-11")) {
            dia(data);
            agendador.verificar();
        }

        assertThat(mensagens(usuario)).hasSize(4);
        assertThat(mensagens(usuario).get(0)).contains("Vence em 3 dias", "Aluguel");
        assertThat(mensagens(usuario).get(1)).contains("Vence amanhã", "Aluguel");
        assertThat(mensagens(usuario).get(2)).contains("Vence hoje", "Aluguel");
        assertThat(mensagens(usuario).get(3)).contains("Venceu ontem", "Aluguel");
    }

    @Test
    void os_dias_sao_os_de_sao_paulo() {
        UUID usuario = conectado();
        pendente(usuario, "Luz", "2027-01-08");

        agora = Instant.parse("2027-01-09T01:00:00Z"); // 08/01 22h em São Paulo, já dia 9 em UTC
        agendador.verificar();

        assertThat(mensagens(usuario)).singleElement().asString().contains("Vence hoje");
    }

    @Test
    void paga_agendada_vencida_ha_mais_tempo_e_datas_fora_dos_momentos_nao_geram_mensagem() {
        UUID usuario = conectado();
        despesa(usuario, "Paga", "10.00", StatusDespesa.PAGA, "2027-01-08");
        despesa(usuario, "Agendada", "10.00", StatusDespesa.AGENDADA, "2027-01-08");
        for (String data : List.of("2027-01-06", "2027-01-01", "2027-01-10", "2027-01-12")) {
            pendente(usuario, "Fora " + data, data);
        }

        agendador.verificar();

        assertThat(mensagens(usuario)).isEmpty();
        assertThat(consultar.pendentesDeVerificacao()).isEmpty();
    }

    @Test
    void junta_tudo_numa_mensagem_no_formato_do_design() {
        UUID usuario = conectado();
        despesa(usuario, "Em três", "5.00", StatusDespesa.PENDENTE, "2027-01-11");
        despesa(usuario, "Amanhã", "6.00", StatusDespesa.PENDENTE, "2027-01-09");
        despesa(usuario, "Luz", "150.00", StatusDespesa.PENDENTE, "2027-01-08");
        despesa(usuario, "Aluguel", "1200.00", StatusDespesa.PENDENTE, "2027-01-08");
        despesa(usuario, "Internet", "100.00", StatusDespesa.PENDENTE, "2027-01-07");

        agendador.verificar();

        assertThat(mensagens(usuario)).containsExactly("""
                🔔 Contas a pagar

                Venceu ontem
                • Internet — R$ 100,00 (07/01)

                Vence hoje
                • Aluguel — R$ 1.200,00 (08/01)
                • Luz — R$ 150,00 (08/01)

                Vence amanhã
                • Amanhã — R$ 6,00 (09/01)

                Vence em 3 dias
                • Em três — R$ 5,00 (11/01)

                Total: R$ 1.461,00""");
    }

    @Test
    void duas_no_mesmo_dia_somam_o_total_e_blocos_vazios_nao_aparecem() {
        UUID usuario = conectado();
        despesa(usuario, "Aluguel", "1200.00", StatusDespesa.PENDENTE, "2027-01-08");
        despesa(usuario, "Luz", "150.00", StatusDespesa.PENDENTE, "2027-01-08");

        agendador.verificar();

        assertThat(mensagens(usuario)).singleElement().asString()
                .contains("Aluguel", "Luz", "(08/01)", "Total: R$ 1.350,00")
                .doesNotContain("Venceu ontem", "Vence amanhã", "Vence em 3 dias", "e mais");
    }

    @Test
    void com_35_lista_30_na_ordem_soma_todas_e_nao_repete_nenhuma() {
        UUID usuario = conectado();
        IntStream.rangeClosed(1, 5).forEach(i -> pendente(usuario, "Depois %02d".formatted(i), "2027-01-11"));
        IntStream.rangeClosed(1, 30).forEach(i -> pendente(usuario, "Hoje %02d".formatted(31 - i), "2027-01-08"));

        agendador.verificar();

        String texto = mensagens(usuario).get(0);
        assertThat(texto.lines().filter(l -> l.startsWith("•")).map(l -> l.substring(2, l.indexOf(" —"))))
                .containsExactlyElementsOf(IntStream.rangeClosed(1, 30).mapToObj("Hoje %02d"::formatted).toList());
        assertThat(texto).endsWith("Total: R$ 3.500,00\n… e mais 5 despesas").doesNotContain("Vence em 3 dias");

        reconectarEVerificar(usuario);
        assertThat(mensagens(usuario)).hasSize(1);
    }

    @Test
    void uma_fora_do_limite_usa_o_singular_e_exatamente_30_nao_tem_excedente() {
        UUID com31 = conectado();
        UUID com30 = conectado();
        IntStream.rangeClosed(1, 31).forEach(i -> pendente(com31, "Conta %02d".formatted(i), "2027-01-08"));
        IntStream.rangeClosed(1, 30).forEach(i -> pendente(com30, "Conta %02d".formatted(i), "2027-01-08"));

        agendador.verificar();

        assertThat(mensagens(com31).get(0)).endsWith("\n… e mais 1 despesa");
        assertThat(mensagens(com30).get(0)).endsWith("Total: R$ 3.000,00");
    }

    @Test
    void falha_do_alerta_de_meta_nao_reenvia_o_vencimento_ja_aceito() {
        UUID usuario = conectado();
        new TransactionTemplate(transacoes).executeWithoutResult(status -> {
            salvarMeta.salvar(new MetaEconomia(null, YearMonth.of(2027, 1), new BigDecimal("1000.00"), usuario));
            salvarReceita.salvar(new Receita(null, "Salário", new BigDecimal("800.00"), YearMonth.of(2027, 1),
                    CategoriaReceita.SALARIO, usuario));
        });
        pendente(usuario, "Aluguel", "2027-01-08");
        resposta = texto -> texto.contains("Contas a pagar") ? ResultadoEnvio.ENVIADO : ResultadoEnvio.FALHA;

        agendador.verificar();
        proximaHora();

        assertThat(mensagens(usuario).stream().filter(t -> t.contains("Contas a pagar"))).hasSize(1);
        assertThat(mensagens(usuario).stream().filter(t -> !t.contains("Contas a pagar"))).hasSize(2);
    }

    @Test
    void envio_recusado_e_tentado_de_novo_no_mesmo_dia_e_para_quando_aceito() {
        UUID usuario = conectado();
        Despesa aluguel = pendente(usuario, "Aluguel", "2027-01-08");
        resposta = texto -> ResultadoEnvio.FALHA;
        agendador.verificar();
        assertThat(avisados.findByDespesaIdIn(List.of(aluguel.id()))).isEmpty();

        resposta = texto -> ResultadoEnvio.ENVIADO;
        proximaHora();
        proximaHora();

        assertThat(mensagens(usuario)).hasSize(2);
        assertThat(avisados.findByDespesaIdIn(List.of(aluguel.id()))).hasSize(1);
    }

    @Test
    void data_alterada_vale_para_os_avisos_da_nova_data() {
        UUID usuario = conectado();
        Despesa aluguel = pendente(usuario, "Aluguel", "2027-01-08");
        agendador.verificar();

        editar.editar(aluguel.id(), new Despesa(aluguel.id(), "Aluguel", aluguel.valor(), StatusDespesa.PENDENTE,
                aluguel.competencia(), aluguel.categoria(), null, null, LocalDate.parse("2027-01-09"), false), usuario);
        reconectarEVerificar(usuario);
        dia("2027-01-09");
        agendador.verificar();

        assertThat(mensagens(usuario)).hasSize(3);
        assertThat(mensagens(usuario).get(1)).contains("Vence amanhã", "(09/01)");
        assertThat(mensagens(usuario).get(2)).contains("Vence hoje", "(09/01)");
    }

    @Test
    void cadastro_depois_da_verificacao_do_dia_nao_recebe_vence_hoje() {
        UUID usuario = conectado();
        agendador.verificar();

        pendente(usuario, "Tardia", "2027-01-08");
        proximaHora();

        assertThat(mensagens(usuario)).isEmpty();
    }

    @Test
    void sem_telegram_nada_e_enviado_nem_registrado() {
        Despesa sozinha = pendente(UUID.randomUUID(), "Sem Telegram", "2027-01-08");

        agendador.verificar();

        assertThat(enviadas).isEmpty();
        assertThat(avisados.findByDespesaIdIn(List.of(sozinha.id()))).isEmpty();
    }

    @Test
    void cada_usuario_recebe_so_as_proprias_despesas() {
        UUID ana = conectado();
        UUID bia = conectado();
        pendente(ana, "Da Ana", "2027-01-08");
        pendente(bia, "Da Bia", "2027-01-08");

        agendador.verificar();

        assertThat(mensagens(ana)).singleElement().asString().contains("Da Ana").doesNotContain("Da Bia");
        assertThat(mensagens(bia)).singleElement().asString().contains("Da Bia").doesNotContain("Da Ana");
    }

    @Test
    void bot_bloqueado_remove_o_vinculo() {
        UUID usuario = conectado();
        pendente(usuario, "Aluguel", "2027-01-08");
        resposta = texto -> ResultadoEnvio.CHAT_BLOQUEADO;

        agendador.verificar();

        assertThat(vinculo.consultar(usuario).conectado()).isFalse();
    }

    @Test
    void despesa_ja_avisada_pode_ser_removida_e_o_registro_vai_junto() {
        UUID usuario = conectado();
        Despesa aluguel = pendente(usuario, "Aluguel", "2027-01-08");
        agendador.verificar();

        remover.remover(aluguel.id(), usuario);

        assertThat(avisados.findByDespesaIdIn(List.of(aluguel.id()))).isEmpty();
    }
}
