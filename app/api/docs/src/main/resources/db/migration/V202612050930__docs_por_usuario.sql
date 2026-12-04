-- E0b: notas, anexos e contatos pertencem a um usuario. O que ja existia vai para o ADMIN inicial (id 1).
-- Sem FK para usuario (modulos independentes); o isolamento e garantido pelos adaptadores da api.
-- documento_versao segue a nota (so e lida depois de conferir o dono da nota).

ALTER TABLE documento ADD COLUMN usuario_id bigint NOT NULL DEFAULT 1;
ALTER TABLE documento ALTER COLUMN usuario_id DROP DEFAULT;
ALTER TABLE documento DROP CONSTRAINT uk_documento_caminho;
ALTER TABLE documento ADD CONSTRAINT uk_documento_caminho UNIQUE (usuario_id, caminho);
-- usuario_id na frente dos indices de listagem
DROP INDEX idx_documento_squad;
CREATE INDEX idx_documento_squad ON documento (usuario_id, squad, projeto, data DESC) WHERE excluido_em IS NULL;
DROP INDEX idx_documento_tipo;
CREATE INDEX idx_documento_tipo ON documento (usuario_id, tipo, data DESC) WHERE excluido_em IS NULL;
DROP INDEX idx_documento_lixeira;
CREATE INDEX idx_documento_lixeira ON documento (usuario_id, excluido_em DESC) WHERE excluido_em IS NOT NULL;
-- idx_documento_busca (GIN) e idx_documento_tags continuam: o filtro por usuario_id e aplicado junto

ALTER TABLE anexo ADD COLUMN usuario_id bigint NOT NULL DEFAULT 1;
ALTER TABLE anexo ALTER COLUMN usuario_id DROP DEFAULT;
CREATE INDEX idx_anexo_usuario ON anexo (usuario_id);

ALTER TABLE contato ADD COLUMN usuario_id bigint NOT NULL DEFAULT 1;
ALTER TABLE contato ALTER COLUMN usuario_id DROP DEFAULT;
DROP INDEX uk_contato_email;
CREATE UNIQUE INDEX uk_contato_email ON contato (usuario_id, grupo, lower(email));
