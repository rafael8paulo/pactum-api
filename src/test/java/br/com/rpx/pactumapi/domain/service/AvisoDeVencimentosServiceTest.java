package br.com.rpx.pactumapi.domain.service;

import br.com.rpx.pactumapi.domain.model.AvisoDeVencimentos;
import br.com.rpx.pactumapi.domain.model.AvisoVencimento;
import br.com.rpx.pactumapi.domain.model.CategoriaDespesa;
import br.com.rpx.pactumapi.domain.model.Despesa;
import br.com.rpx.pactumapi.domain.model.DespesaAVencer;
import br.com.rpx.pactumapi.domain.model.MomentoVencimento;
import br.com.rpx.pactumapi.domain.model.StatusDespesa;
import br.com.rpx.pactumapi.domain.model.VinculoTelegram;
import br.com.rpx.pactumapi.domain.port.out.AvisoVencimentoPort;
import br.com.rpx.pactumapi.domain.port.out.BuscarDespesasPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AvisoDeVencimentosServiceTest {

    private static final LocalDate HOJE = LocalDate.of(2027, 1, 8);
    /** 23h30 do dia 8 em São Paulo, já dia 9 em UTC. */
    private static final Instant AGORA = Instant.parse("2027-01-09T02:30:00Z");

    @Mock BuscarDespesasPort despesasPort;
    @Mock AvisoVencimentoPort avisoPort;
    @Captor ArgumentCaptor<List<AvisoVencimento>> registrados;

    private final UUID usuarioId = UUID.randomUUID();
    private final VinculoTelegram vinculo = new VinculoTelegram(usuarioId, 42L, AGORA, null);

    private AvisoDeVencimentosService service() {
        return new AvisoDeVencimentosService(despesasPort, avisoPort,
                Clock.fixed(AGORA, ZoneId.of("America/Sao_Paulo")));
    }

    private Despesa despesa(String descricao, LocalDate vencimento) {
        return new Despesa(UUID.randomUUID(), descricao, BigDecimal.TEN, StatusDespesa.PENDENTE,
                YearMonth.from(vencimento), CategoriaDespesa.OUTROS, usuarioId, null, vencimento, false);
    }

    private void pendentes(Despesa... despesas) {
        when(despesasPort.buscarPendentesComVencimentoEm(any(), eq(usuarioId))).thenReturn(List.of(despesas));
    }

    @Test
    void deve_consultar_somente_ontem_hoje_amanha_e_em_tres_dias() {
        pendentes();

        assertThat(service().devidos(vinculo)).isEmpty();

        verify(despesasPort).buscarPendentesComVencimentoEm(
                List.of(HOJE.minusDays(1), HOJE, HOJE.plusDays(1), HOJE.plusDays(3)), usuarioId);
    }

    @Test
    void deve_classificar_e_ordenar_por_momento_e_descricao() {
        pendentes(despesa("Zelador", HOJE), despesa("Internet", HOJE.plusDays(3)),
                despesa("Água", HOJE), despesa("Luz", HOJE.plusDays(1)), despesa("Gás", HOJE.minusDays(1)));

        AvisoDeVencimentos aviso = service().devidos(vinculo).orElseThrow();

        assertThat(aviso.chatId()).isEqualTo(42L);
        assertThat(aviso.itens()).extracting(item -> item.despesa().descricao(), DespesaAVencer::momento)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Gás", MomentoVencimento.VENCEU_ONTEM),
                        org.assertj.core.groups.Tuple.tuple("Água", MomentoVencimento.VENCE_HOJE),
                        org.assertj.core.groups.Tuple.tuple("Zelador", MomentoVencimento.VENCE_HOJE),
                        org.assertj.core.groups.Tuple.tuple("Luz", MomentoVencimento.VENCE_AMANHA),
                        org.assertj.core.groups.Tuple.tuple("Internet", MomentoVencimento.VENCE_EM_3_DIAS));
    }

    @Test
    void nao_deve_repetir_o_aviso_do_mesmo_momento_e_data() {
        Despesa luz = despesa("Luz", HOJE);
        pendentes(luz);
        when(avisoPort.buscarEnviados(List.of(luz.id())))
                .thenReturn(Set.of(new AvisoVencimento(luz.id(), HOJE, MomentoVencimento.VENCE_HOJE)));

        assertThat(service().devidos(vinculo)).isEmpty();
    }

    @Test
    void deve_avisar_de_novo_quando_a_data_ou_o_momento_mudam() {
        Despesa luz = despesa("Luz", HOJE);
        pendentes(luz);
        when(avisoPort.buscarEnviados(any())).thenReturn(Set.of(
                new AvisoVencimento(luz.id(), HOJE.plusDays(1), MomentoVencimento.VENCE_HOJE),
                new AvisoVencimento(luz.id(), HOJE, MomentoVencimento.VENCE_AMANHA)));

        assertThat(service().devidos(vinculo)).isPresent();
    }

    @Test
    void deve_registrar_todas_as_despesas_quando_passam_do_limite_da_mensagem() {
        pendentes(IntStream.range(0, 35).mapToObj(i -> despesa("d" + i, HOJE)).toArray(Despesa[]::new));
        AvisoDeVencimentos aviso = service().devidos(vinculo).orElseThrow();

        service().registrarEnvio(aviso);

        verify(avisoPort).registrar(registrados.capture(), eq(AGORA));
        assertThat(registrados.getValue()).hasSize(35);
    }
}
