-- E0b: cada squad, projeto e tarefa pertence a um usuario. O que ja existia vai para o ADMIN inicial (id 1).
-- Sem FK para usuario: o modulo tarefas nao depende do modulo acesso; o isolamento e garantido pelos
-- adaptadores da api (toda consulta filtra pelo usuario da sessao).

ALTER TABLE squad ADD COLUMN usuario_id bigint NOT NULL DEFAULT 1;
ALTER TABLE squad ALTER COLUMN usuario_id DROP DEFAULT;
ALTER TABLE squad DROP CONSTRAINT uk_squad_slug;
-- slug unico por usuario; tambem serve de indice da listagem do usuario
ALTER TABLE squad ADD CONSTRAINT uk_squad_slug UNIQUE (usuario_id, slug);

ALTER TABLE projeto ADD COLUMN usuario_id bigint NOT NULL DEFAULT 1;
ALTER TABLE projeto ALTER COLUMN usuario_id DROP DEFAULT;
CREATE INDEX idx_projeto_usuario ON projeto (usuario_id);

ALTER TABLE tarefa ADD COLUMN usuario_id bigint NOT NULL DEFAULT 1;
ALTER TABLE tarefa ALTER COLUMN usuario_id DROP DEFAULT;
-- listagem do usuario sem filtro de squad, na ordem do board
CREATE INDEX idx_tarefa_usuario ON tarefa (usuario_id, status, ordem);
