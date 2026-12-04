-- E0b: cada lembrete pertence a um usuario. O que ja existia vai para o ADMIN inicial (id 1).
-- Sem FK para usuario (modulos independentes); o isolamento e garantido pelos adaptadores da api.
-- disparo continua ligado ao lembrete (o agendador e um processo do sistema e varre todos).

ALTER TABLE lembrete ADD COLUMN usuario_id bigint NOT NULL DEFAULT 1;
ALTER TABLE lembrete ALTER COLUMN usuario_id DROP DEFAULT;
-- listagem do usuario pela proxima ocorrencia
CREATE INDEX idx_lembrete_usuario ON lembrete (usuario_id, proxima_ocorrencia);
