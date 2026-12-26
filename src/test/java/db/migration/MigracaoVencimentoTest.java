package db.migration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MigracaoVencimentoTest {

    private final DriverManagerDataSource banco =
            new DriverManagerDataSource("jdbc:h2:mem:migracao-v10;DB_CLOSE_DELAY=-1", "sa", "");
    private final JdbcTemplate jdbc = new JdbcTemplate(banco);

    private void migrarAte(String versao) {
        Flyway.configure().dataSource(banco).locations("classpath:db/migration").target(versao).load().migrate();
    }

    private void inserir(String descricao, String status, LocalDate competencia) {
        jdbc.update("""
                INSERT INTO despesas (id, descricao, valor, status, competencia, categoria, usuario_id,
                                      created_at, updated_at)
                VALUES (?, ?, 10.50, ?, ?, 'OUTROS', ?, TIMESTAMP '2026-01-01 10:00:00',
                        TIMESTAMP '2026-01-02 10:00:00')
                """, UUID.randomUUID(), descricao, status, Date.valueOf(competencia), UUID.randomUUID());
    }

    private List<Map<String, Object>> despesas(String colunas) {
        return jdbc.queryForList("SELECT " + colunas + " FROM despesas ORDER BY descricao");
    }

    @Test
    void deve_preencher_o_vencimento_sem_alterar_os_demais_campos_quando_migra_da_v9() {
        migrarAte("9");
        inserir("antiga paga", "PAGA", LocalDate.of(2026, 1, 1));
        inserir("outra do mesmo mes", "PENDENTE", LocalDate.of(2026, 1, 1));
        inserir("proxima", "AGENDADA", LocalDate.of(2027, 2, 1));
        String originais = "id, descricao, valor, status, competencia, categoria, usuario_id, "
                + "conta_recorrente_id, created_at, updated_at";
        List<Map<String, Object>> antes = despesas(originais);

        migrarAte("latest");

        assertThat(despesas(originais)).isEqualTo(antes);
        assertThat(despesas("data_vencimento, vencimento_automatico"))
                .extracting(linha -> linha.get("data_vencimento"), linha -> linha.get("vencimento_automatico"))
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(Date.valueOf("2026-01-08"), true),
                        org.assertj.core.groups.Tuple.tuple(Date.valueOf("2026-01-08"), true),
                        org.assertj.core.groups.Tuple.tuple(Date.valueOf("2027-02-05"), true));
        assertThat(jdbc.queryForObject("""
                SELECT is_nullable FROM information_schema.columns
                WHERE LOWER(table_name) = 'despesas' AND LOWER(column_name) = 'data_vencimento'
                """, String.class)).isEqualTo("NO");
    }
}
