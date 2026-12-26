CREATE TABLE alertas_vencimento (
    despesa_id      UUID                     NOT NULL,
    data_vencimento DATE                     NOT NULL,
    momento         VARCHAR(20)              NOT NULL,
    enviado_em      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT alertas_vencimento_pkey PRIMARY KEY (despesa_id, data_vencimento, momento),
    CONSTRAINT alertas_vencimento_despesa_fk FOREIGN KEY (despesa_id) REFERENCES despesas (id) ON DELETE CASCADE
);
