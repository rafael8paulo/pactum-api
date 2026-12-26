package db.migration;

import br.com.rpx.pactumapi.domain.model.CalendarioBancario;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Preenche o vencimento das despesas existentes com o 5º dia útil da competência. É em Java para
 * usar o mesmo calendário da aplicação. Em SQL comum ao PostgreSQL e ao H2 dos testes.
 */
public class V10__Vencimento_das_despesas extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws SQLException {
        Connection conexao = context.getConnection();
        try (Statement comando = conexao.createStatement()) {
            comando.execute("ALTER TABLE despesas ADD COLUMN data_vencimento DATE");
            comando.execute("ALTER TABLE despesas ADD COLUMN vencimento_automatico BOOLEAN NOT NULL DEFAULT TRUE");
            preencher(conexao, competencias(comando));
            comando.execute("ALTER TABLE despesas ALTER COLUMN data_vencimento SET NOT NULL");
        }
    }

    private List<LocalDate> competencias(Statement comando) throws SQLException {
        List<LocalDate> competencias = new ArrayList<>();
        try (ResultSet resultado = comando.executeQuery("SELECT DISTINCT competencia FROM despesas")) {
            while (resultado.next()) {
                competencias.add(resultado.getDate(1).toLocalDate());
            }
        }
        return competencias;
    }

    private void preencher(Connection conexao, List<LocalDate> competencias) throws SQLException {
        try (PreparedStatement atualizacao = conexao.prepareStatement(
                "UPDATE despesas SET data_vencimento = ? WHERE competencia = ?")) {
            for (LocalDate competencia : competencias) {
                atualizacao.setDate(1, Date.valueOf(CalendarioBancario.quintoDiaUtil(YearMonth.from(competencia))));
                atualizacao.setDate(2, Date.valueOf(competencia));
                atualizacao.addBatch();
            }
            atualizacao.executeBatch();
        }
    }
}
