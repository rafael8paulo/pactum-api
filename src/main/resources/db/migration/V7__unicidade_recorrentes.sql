-- Uma despesa por conta recorrente e competência, e um só valor vigente por conta (QUAL-03).
-- Nada é apagado: entre as repetidas, fica vinculada a paga e, em empate, a mais antiga;
-- as demais viram despesas comuns. Depois não há como saber quais foram desvinculadas.
UPDATE despesas SET conta_recorrente_id = NULL
WHERE id IN (
    SELECT r.id FROM (
        SELECT id, ROW_NUMBER() OVER (
                   PARTITION BY conta_recorrente_id, competencia
                   ORDER BY CASE WHEN status = 'PAGA' THEN 0 ELSE 1 END, created_at, id) AS posicao
        FROM despesas
        WHERE conta_recorrente_id IS NOT NULL
    ) r
    WHERE r.posicao > 1
);

-- Registros vigentes excedentes: encerrados na data de início do mais recente, que continua vigente.
UPDATE historico_valor_conta_recorrente h
SET vigente_ate = (
    SELECT MAX(m.vigente_desde) FROM historico_valor_conta_recorrente m
    WHERE m.conta_recorrente_id = h.conta_recorrente_id AND m.vigente_ate IS NULL
)
WHERE h.id IN (
    SELECT r.id FROM (
        SELECT id, ROW_NUMBER() OVER (
                   PARTITION BY conta_recorrente_id
                   ORDER BY vigente_desde DESC, created_at DESC, id DESC) AS posicao
        FROM historico_valor_conta_recorrente
        WHERE vigente_ate IS NULL
    ) r
    WHERE r.posicao > 1
);

-- Valores nulos não conflitam entre si: despesas comuns ficam fora do limite.
CREATE UNIQUE INDEX despesas_conta_competencia_uk ON despesas (conta_recorrente_id, competencia);
DROP INDEX despesas_conta_recorrente_id_idx;
