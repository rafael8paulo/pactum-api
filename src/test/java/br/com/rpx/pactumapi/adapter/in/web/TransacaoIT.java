package br.com.rpx.pactumapi.adapter.in.web;

import br.com.rpx.pactumapi.adapter.out.persistence.HistoricoValorPersistenceAdapter;
import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.ContaRecorrente;
import br.com.rpx.pactumapi.domain.model.FrequenciaCobranca;
import br.com.rpx.pactumapi.domain.model.HistoricoValorContaRecorrente;
import br.com.rpx.pactumapi.domain.model.StatusContaRecorrente;
import br.com.rpx.pactumapi.domain.port.in.CadastrarContaRecorrenteUseCase;
import br.com.rpx.pactumapi.domain.port.in.EditarContaRecorrenteUseCase;
import br.com.rpx.pactumapi.domain.port.in.ListarContasRecorrentesUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;

/** Sem {@code @Transactional} no teste: cada caso de uso precisa abrir e desfazer a própria transação. */
@SpringBootTest
class TransacaoIT {

    @Autowired CadastrarContaRecorrenteUseCase cadastrar;
    @Autowired EditarContaRecorrenteUseCase editar;
    @Autowired ListarContasRecorrentesUseCase listar;
    @MockitoSpyBean HistoricoValorPersistenceAdapter historico;

    private final UUID usuarioId = UUID.randomUUID();

    @Test
    void falha_no_historico_do_cadastro_nao_cria_a_conta() {
        falharAoAbrirRegistro();

        assertThatThrownBy(() -> cadastrar.cadastrar(conta("39.90"), usuarioId))
                .hasMessageContaining("falha forçada");

        assertThat(listar.listar(null, usuarioId)).isEmpty();
    }

    @Test
    void falha_no_historico_do_reajuste_mantem_o_valor_anterior_vigente() {
        UUID id = cadastrar.cadastrar(conta("39.90"), usuarioId).id();
        falharAoAbrirRegistro();

        assertThatThrownBy(() -> editar.editar(id, conta("44.90"), usuarioId))
                .hasMessageContaining("falha forçada");

        assertThat(listar.listar(null, usuarioId)).singleElement()
                .satisfies(c -> assertThat(c.valorPadrao()).isEqualByComparingTo("39.90"));
        assertThat(vigentes(id)).singleElement()
                .satisfies(h -> assertThat(h.valor()).isEqualByComparingTo("39.90"));
    }

    @Test
    void dois_reajustes_no_mesmo_dia_deixam_so_o_ultimo_vigente() {
        UUID id = cadastrar.cadastrar(conta("39.90"), usuarioId).id();

        editar.editar(id, conta("44.90"), usuarioId);
        editar.editar(id, conta("49.90"), usuarioId);

        assertThat(historico.buscarPorContaRecorrenteOrdenado(id)).hasSize(3);
        assertThat(vigentes(id)).singleElement()
                .satisfies(h -> assertThat(h.valor()).isEqualByComparingTo("49.90"));
    }

    /** O registro anterior é encerrado normalmente; só a abertura do novo falha. */
    private void falharAoAbrirRegistro() {
        doThrow(new IllegalStateException("falha forçada"))
                .when(historico).salvar(argThat(h -> h != null && h.vigenteAte() == null));
    }

    private List<HistoricoValorContaRecorrente> vigentes(UUID contaId) {
        return historico.buscarPorContaRecorrenteOrdenado(contaId).stream()
                .filter(h -> h.vigenteAte() == null)
                .toList();
    }

    private ContaRecorrente conta(String valor) {
        return new ContaRecorrente(null, "Streaming", new BigDecimal(valor), CategoriaDespesa.LAZER, null,
                YearMonth.of(2026, 1), null, StatusContaRecorrente.ATIVA, usuarioId,
                FrequenciaCobranca.MENSAL, null, LocalDate.of(2026, 1, 1));
    }
}
