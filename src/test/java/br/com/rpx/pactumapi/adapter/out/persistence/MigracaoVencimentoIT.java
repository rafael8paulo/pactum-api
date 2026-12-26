package br.com.rpx.pactumapi.adapter.out.persistence;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.sql.Date;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Migra até a V9, insere dados como os de produção e aplica o resto. */
class MigracaoVencimentoIT {

    private final DriverManagerDataSource banco = new DriverManagerDataSource(
            "jdbc:h2:mem:migracaovencimentoit;DB_CLOSE_DELAY=-1", "sa", "");
    private final JdbcTemplate sql = new JdbcTemplate(banco);
    private final UUID usuario = UUID.randomUUID();
    private final LocalDateTime antes = LocalDateTime.of(2026, 1, 2, 3, 4, 5);


    @Test
    void preenche_as_despesas_existentes_sem_alterar_os_demais_dados() {
        Flyway.configure().dataSource(banco).locations("classpath:db/migration")
                .target(MigrationVersion.fromVersion("9")).load().migrate();
        UUID conta = UUID.randomUUID();
        sql.update("INSERT INTO contas_recorrentes (id, descricao, valor_padrao, categoria, dia_vencimento,"
                        + " competencia_inicio, status, usuario_id, created_at, updated_at, frequencia,"
                        + " data_base_cobranca) VALUES (?, 'Aluguel', 100, 'OUTROS', 20, DATE '2026-02-01', 'ATIVA',"
                        + " ?, ?, ?, 'MENSAL', DATE '2026-02-20')",
                conta, usuario, antes, antes);
        UUID paga = inserir("Paga antiga", "PAGA", "2026-01-01", null);
        UUID recorrente = inserir("Recorrente antiga", "PENDENTE", "2026-02-01", conta);
        UUID carnaval = inserir("Carnaval", "AGENDADA", "2025-03-01", null);
        UUID futura = inserir("Futura", "PENDENTE", "2027-01-01", null);
        UUID mesmoMes = inserir("Outra paga", "PAGA", "2026-01-01", null);
        Map<UUID, Map<String, Object>> originais = linhas(paga, recorrente, carnaval, futura, mesmoMes);

        Flyway.configure().dataSource(banco).locations("classpath:db/migration").load().migrate();

        assertThat(vencimento(paga)).isEqualTo(Date.valueOf("2026-01-08"));
        assertThat(vencimento(mesmoMes)).isEqualTo(Date.valueOf("2026-01-08"));
        assertThat(vencimento(recorrente)).isEqualTo(Date.valueOf("2026-02-06")); // e não o dia 20 da conta
        assertThat(vencimento(carnaval)).isEqualTo(Date.valueOf("2025-03-11"));
        assertThat(vencimento(futura)).isEqualTo(Date.valueOf("2027-01-08"));
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM despesas WHERE vencimento_automatico", Integer.class))
                .isEqualTo(5);
        originais.forEach((id, original) -> {
            Map<String, Object> atual = linhas(id).get(id);
            original.forEach((coluna, valor) -> assertThat(atual.get(coluna)).as(coluna).isEqualTo(valor));
        });
        assertThatThrownBy(() -> sql.update("UPDATE despesas SET data_vencimento = NULL WHERE id = ?", paga))
                .isInstanceOf(DataIntegrityViolationException.class);

        // a tabela dos avisos é única por despesa, data e momento, e some com a despesa
        String insercao = "INSERT INTO alertas_vencimento (despesa_id, data_vencimento, momento, enviado_em)"
                + " VALUES (?, DATE '2027-01-08', 'VENCE_HOJE', CURRENT_TIMESTAMP)";
        sql.update(insercao, futura);
        assertThatThrownBy(() -> sql.update(insercao, futura)).isInstanceOf(DataIntegrityViolationException.class);
        sql.update("DELETE FROM despesas WHERE id = ?", futura);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM alertas_vencimento", Integer.class)).isZero();
    }

    private UUID inserir(String descricao, String status, String competencia, UUID conta) {
        UUID id = UUID.randomUUID();
        sql.update("INSERT INTO despesas (id, descricao, valor, status, competencia, categoria, usuario_id,"
                        + " conta_recorrente_id, created_at, updated_at) VALUES (?, ?, 123.45, ?, ?, 'OUTROS', ?, ?, ?, ?)",
                id, descricao, status, Date.valueOf(competencia), usuario, conta, antes, antes);
        return id;
    }

    private Map<UUID, Map<String, Object>> linhas(UUID... ids) {
        Map<UUID, Map<String, Object>> linhas = new LinkedHashMap<>();
        for (UUID id : List.of(ids)) {
            linhas.put(id, sql.queryForMap("SELECT * FROM despesas WHERE id = ?", id));
        }
        return linhas;
    }

    private Date vencimento(UUID id) {
        return sql.queryForObject("SELECT data_vencimento FROM despesas WHERE id = ?", Date.class, id);
    }
}
