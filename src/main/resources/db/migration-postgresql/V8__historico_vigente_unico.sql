-- Índice parcial, que o H2 dos testes não suporta: por isso fica fora de db/migration.
CREATE UNIQUE INDEX historico_valor_vigente_uk
    ON historico_valor_conta_recorrente (conta_recorrente_id)
    WHERE vigente_ate IS NULL;
