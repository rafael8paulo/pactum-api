-- Índices das consultas por usuário (listagens, resumo e histórico).
CREATE INDEX despesas_usuario_competencia_idx   ON despesas (usuario_id, competencia);
CREATE INDEX receitas_usuario_competencia_idx   ON receitas (usuario_id, competencia);
CREATE INDEX patrimonio_usuario_competencia_idx ON patrimonio (usuario_id, competencia);
CREATE INDEX contas_recorrentes_usuario_idx     ON contas_recorrentes (usuario_id, status);
CREATE INDEX formas_pagamento_usuario_idx       ON formas_pagamento (usuario_id);
