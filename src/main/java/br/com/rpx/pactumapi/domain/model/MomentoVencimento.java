package br.com.rpx.pactumapi.domain.model;

/** Quando uma despesa pendente é avisada. A ordem de declaração é a ordem dos blocos na mensagem. */
public enum MomentoVencimento {
    VENCEU_ONTEM(-1, "Venceu ontem"),
    VENCE_HOJE(0, "Vence hoje"),
    VENCE_AMANHA(1, "Vence amanhã"),
    VENCE_EM_3_DIAS(3, "Vence em 3 dias");

    private final int diasAteOVencimento;
    private final String titulo;

    MomentoVencimento(int diasAteOVencimento, String titulo) {
        this.diasAteOVencimento = diasAteOVencimento;
        this.titulo = titulo;
    }

    public int diasAteOVencimento() {
        return diasAteOVencimento;
    }

    public String titulo() {
        return titulo;
    }
}
