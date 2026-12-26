package br.com.rpx.pactumapi.adapter.in.web;

import br.com.rpx.pactumapi.DespesasDeTeste;
import br.com.rpx.pactumapi.adapter.out.persistence.DespesaPersistenceAdapter;
import br.com.rpx.pactumapi.domain.exception.LancamentoDuplicadoException;
import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import br.com.rpx.pactumapi.domain.port.in.EditarDespesaUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;

@SpringBootTest
class EdicaoDespesaRecorrenteIT {

    private static final YearMonth JULHO = YearMonth.of(2026, 7);
    private static final YearMonth AGOSTO = YearMonth.of(2026, 8);

    @Autowired EditarDespesaUseCase editar;
    @MockitoSpyBean DespesaPersistenceAdapter despesas;

    private final UUID usuarioId = UUID.randomUUID();
    private final UUID contaId = UUID.randomUUID();

    @Test
    void competencia_ocupada_e_recusada_e_a_despesa_nao_muda_de_mes() {
        Despesa julho = gerada(JULHO);
        gerada(AGOSTO);

        assertThatThrownBy(() -> mover(julho, AGOSTO, "100.00")).isInstanceOf(LancamentoDuplicadoException.class);

        assertThat(recarregar(julho).competencia()).isEqualTo(JULHO);
    }

    @Test
    void competencia_livre_e_salva_e_mantem_o_vinculo() {
        Despesa julho = gerada(JULHO);

        mover(julho, AGOSTO, "100.00");

        assertThat(recarregar(julho)).extracting(Despesa::competencia, Despesa::contaRecorrenteId)
                .containsExactly(AGOSTO, contaId);
    }

    @Test
    void mudar_so_o_valor_e_salvo() {
        Despesa julho = gerada(JULHO);

        mover(julho, JULHO, "150.00");

        assertThat(recarregar(julho).valor()).isEqualByComparingTo("150.00");
    }

    /** Simula o pedido que passa pela conferência antes de o outro gravar: o banco é a segunda barreira. */
    @Test
    void violacao_descoberta_so_no_fim_da_transacao_vira_conflito_de_integridade() {
        Despesa julho = gerada(JULHO);
        gerada(AGOSTO);
        doReturn(Set.of()).when(despesas).competenciasGeradas(contaId);

        assertThatThrownBy(() -> mover(julho, AGOSTO, "100.00"))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(recarregar(julho).competencia()).isEqualTo(JULHO);
    }

    private Despesa gerada(YearMonth competencia) {
        return despesas.salvar(DespesasDeTeste.despesa(null, "Aluguel", new BigDecimal("100.00"), StatusDespesa.PENDENTE,
                competencia, CategoriaDespesa.OUTROS, usuarioId, contaId));
    }

    private void mover(Despesa despesa, YearMonth competencia, String valor) {
        editar.editar(despesa.id(), DespesasDeTeste.despesa(null, despesa.descricao(), new BigDecimal(valor), despesa.status(),
                competencia, despesa.categoria(), null, null), usuarioId);
    }

    private Despesa recarregar(Despesa despesa) {
        return despesas.buscarPorId(despesa.id()).orElseThrow();
    }
}
