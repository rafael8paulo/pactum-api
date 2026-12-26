package br.com.rpx.pactumapi.adapter.out.persistence;

import br.com.rpx.pactumapi.domain.model.AvisoVencimento;
import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.MomentoVencimento;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import({AvisoVencimentoPersistenceAdapter.class, DespesaPersistenceAdapter.class})
class AvisoVencimentoPersistenceTest {

    private static final LocalDate DIA_8 = LocalDate.of(2027, 1, 8);

    @Autowired AvisoVencimentoPersistenceAdapter avisos;
    @Autowired DespesaPersistenceAdapter despesas;
    @Autowired TestEntityManager entityManager;

    private final UUID usuarioId = UUID.randomUUID();

    private UUID despesa(String descricao, StatusDespesa status, LocalDate vencimento, UUID dono) {
        return despesas.salvar(new Despesa(null, descricao, BigDecimal.TEN, status, YearMonth.of(2027, 1),
                CategoriaDespesa.OUTROS, dono, null, vencimento, false)).id();
    }

    private void sincronizar() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void deve_devolver_os_avisos_registrados_quando_busca_pelas_despesas() {
        UUID id = despesa("Luz", StatusDespesa.PENDENTE, DIA_8, usuarioId);
        var hoje = new AvisoVencimento(id, DIA_8, MomentoVencimento.VENCE_HOJE);
        var outraData = new AvisoVencimento(id, DIA_8.plusDays(1), MomentoVencimento.VENCE_HOJE);

        avisos.registrar(List.of(hoje, outraData), Instant.now());
        sincronizar();

        assertThat(avisos.buscarEnviados(List.of(id))).containsExactlyInAnyOrder(hoje, outraData);
    }

    @Test
    void deve_recusar_o_registro_quando_o_aviso_ja_existe() {
        UUID id = despesa("Luz", StatusDespesa.PENDENTE, DIA_8, usuarioId);
        var aviso = new AvisoVencimento(id, DIA_8, MomentoVencimento.VENCE_HOJE);
        avisos.registrar(List.of(aviso), Instant.now());
        sincronizar();

        assertThatThrownBy(() -> {
            avisos.registrar(List.of(aviso), Instant.now());
            entityManager.flush();
        }).hasStackTraceContaining("ALERTAS_VENCIMENTO");
    }

    @Test
    void deve_remover_os_avisos_quando_a_despesa_e_removida() {
        UUID id = despesa("Luz", StatusDespesa.PENDENTE, DIA_8, usuarioId);
        avisos.registrar(List.of(new AvisoVencimento(id, DIA_8, MomentoVencimento.VENCE_HOJE)), Instant.now());
        sincronizar();

        despesas.remover(id);
        sincronizar();

        assertThat(avisos.buscarEnviados(List.of(id))).isEmpty();
    }

    @Test
    void deve_buscar_somente_pendentes_do_usuario_nas_datas_pedidas() {
        despesa("certa", StatusDespesa.PENDENTE, DIA_8, usuarioId);
        despesa("paga", StatusDespesa.PAGA, DIA_8, usuarioId);
        despesa("agendada", StatusDespesa.AGENDADA, DIA_8, usuarioId);
        despesa("outra data", StatusDespesa.PENDENTE, DIA_8.minusDays(2), usuarioId);
        despesa("alheia", StatusDespesa.PENDENTE, DIA_8, UUID.randomUUID());
        sincronizar();

        assertThat(despesas.buscarPendentesComVencimentoEm(List.of(DIA_8), usuarioId))
                .extracting(Despesa::descricao).containsExactly("certa");
    }

    @Test
    void deve_listar_por_vencimento_e_descricao() {
        despesa("c", StatusDespesa.PENDENTE, DIA_8.plusDays(12), usuarioId);
        despesa("b", StatusDespesa.PENDENTE, DIA_8, usuarioId);
        despesa("a", StatusDespesa.PENDENTE, DIA_8, usuarioId);
        despesa("d", StatusDespesa.PENDENTE, DIA_8.plusDays(2), usuarioId);
        sincronizar();

        assertThat(despesas.buscarPorFiltros(YearMonth.of(2027, 1), null, null, usuarioId))
                .extracting(Despesa::descricao).containsExactly("a", "b", "d", "c");
    }
}
