package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.domain.model.AvisoDeVencimentos;
import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.DespesaAVencer;
import br.com.rpx.pactumapi.domain.model.MomentoVencimento;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class TextoDeVencimentosTest {

    private static DespesaAVencer item(String descricao, String valor, int dia, MomentoVencimento momento) {
        return new DespesaAVencer(new Despesa(UUID.randomUUID(), descricao, new BigDecimal(valor),
                StatusDespesa.PENDENTE, YearMonth.of(2027, 1), CategoriaDespesa.OUTROS, UUID.randomUUID(), null,
                LocalDate.of(2027, 1, dia), true), momento);
    }

    private static String texto(List<DespesaAVencer> itens) {
        return TextoDeVencimentos.de(new AvisoDeVencimentos(UUID.randomUUID(), 1L, itens))
                .replace('\u00a0', ' ');
    }

    private static List<DespesaAVencer> muitas(int quantidade) {
        return IntStream.rangeClosed(1, quantidade)
                .mapToObj(i -> item("conta %02d".formatted(i), "1.00", 8, MomentoVencimento.VENCE_HOJE))
                .toList();
    }

    @Test
    void deve_montar_a_mensagem_em_blocos_com_total() {
        assertThat(texto(List.of(
                item("Internet", "100.00", 7, MomentoVencimento.VENCEU_ONTEM),
                item("Aluguel", "1200.00", 8, MomentoVencimento.VENCE_HOJE))))
                .isEqualTo("""
                        🔔 Contas a pagar

                        Venceu ontem
                        • Internet — R$ 100,00 (07/01)

                        Vence hoje
                        • Aluguel — R$ 1.200,00 (08/01)

                        Total: R$ 1.300,00""");
    }

    @Test
    void nao_deve_informar_excedente_quando_ha_ate_30_despesas() {
        assertThat(texto(muitas(30))).contains("conta 30").endsWith("Total: R$ 30,00");
    }

    @Test
    void deve_listar_30_com_total_de_todas_e_o_excedente_no_fim() {
        assertThat(texto(muitas(35)))
                .contains("conta 30")
                .doesNotContain("conta 31")
                .endsWith("Total: R$ 35,00\n… e mais 5 despesas");
    }

    @Test
    void deve_usar_o_singular_quando_so_uma_fica_de_fora() {
        assertThat(texto(muitas(31))).endsWith("\n… e mais 1 despesa");
    }
}
