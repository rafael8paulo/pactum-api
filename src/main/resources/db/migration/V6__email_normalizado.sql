-- E-mails passam a ser gravados sem espaços nas pontas e em minúsculas (SEG-14).
-- Se duas contas diferirem só na grafia, a restrição usuarios_email_key falha e a
-- migração é desfeita: decida manualmente o que fazer com elas. Consulta prévia:
--   SELECT LOWER(TRIM(email)), COUNT(*) FROM usuarios GROUP BY 1 HAVING COUNT(*) > 1;
UPDATE usuarios SET email = LOWER(TRIM(email)) WHERE email <> LOWER(TRIM(email));
