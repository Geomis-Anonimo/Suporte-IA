-- Migracao unica dos dados do SQLite (app/api/data/api.db) para o PostgreSQL.
-- Rodado pelo migrar-sqlite-para-postgres.sh, que exporta os CSVs para /tmp/migracao-sqlite no container.
-- Tudo numa transacao so (psql -1): se algo falhar, nada fica gravado.
-- Pre-requisito: a api ja subiu uma vez no Postgres (o Flyway criou as tabelas).

-- 1. Seguranca: so roda num banco vazio (nunca mistura nem sobrescreve dados).
DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM lembrete) OR EXISTS (SELECT 1 FROM disparo) OR EXISTS (SELECT 1 FROM squad)
     OR EXISTS (SELECT 1 FROM projeto) OR EXISTS (SELECT 1 FROM tarefa) THEN
    RAISE EXCEPTION 'O banco ja tem dados: a migracao so roda com as tabelas vazias.';
  END IF;
END $$;

-- 2. Tabelas temporarias com os valores crus (tudo texto), como vieram do SQLite.
CREATE TEMP TABLE s_lembrete (id text, titulo text, descricao text, mensagem text, rec_tipo text,
  rec_data_hora text, rec_hora text, rec_dia_semana text, rec_dia_mes text, antecedencia_min text,
  contexto_md text, participantes_json text, proxima_ocorrencia text, proximo_disparo text, ativo text,
  criado_em text) ON COMMIT DROP;
CREATE TEMP TABLE s_disparo (id text, lembrete_id text, ocorrencia text, enviado_em text, status text,
  detalhe text) ON COMMIT DROP;
CREATE TEMP TABLE s_squad (id text, slug text, nome text, ordem text, arquivado text) ON COMMIT DROP;
CREATE TEMP TABLE s_projeto (id text, squad_id text, slug text, nome text, descricao text, contexto_md text,
  arquivado text) ON COMMIT DROP;
CREATE TEMP TABLE s_tarefa (id text, squad_id text, projeto_id text, titulo text, descricao text, status text,
  motivo_bloqueio text, prioridade text, tags_json text, link text, ordem text, criada_em text,
  atualizada_em text, concluida_em text) ON COMMIT DROP;

-- NULL do SQLite foi exportado como \N; texto vazio continua vazio.
\copy s_lembrete FROM '/tmp/migracao-sqlite/lembrete.csv' WITH (FORMAT csv, HEADER true, NULL '\N')
\copy s_disparo  FROM '/tmp/migracao-sqlite/disparo.csv'  WITH (FORMAT csv, HEADER true, NULL '\N')
\copy s_squad    FROM '/tmp/migracao-sqlite/squad.csv'    WITH (FORMAT csv, HEADER true, NULL '\N')
\copy s_projeto  FROM '/tmp/migracao-sqlite/projeto.csv'  WITH (FORMAT csv, HEADER true, NULL '\N')
\copy s_tarefa   FROM '/tmp/migracao-sqlite/tarefa.csv'   WITH (FORMAT csv, HEADER true, NULL '\N')

-- 3. Conversao de tipos. Os ids originais sao mantidos (links e referencias continuam valendo).
--    Datas: epoch millis -> timestamptz; 0/1 -> boolean; *_json -> jsonb.
CREATE FUNCTION pg_temp.instante(ms text) RETURNS timestamptz
  LANGUAGE sql IMMUTABLE AS $$ SELECT to_timestamp(ms::bigint / 1000.0) $$;

INSERT INTO lembrete (id, titulo, descricao, mensagem, rec_tipo, rec_data_hora, rec_hora, rec_dia_semana,
  rec_dia_mes, antecedencia_min, contexto_md, participantes, proxima_ocorrencia, proximo_disparo, ativo, criado_em)
SELECT id::bigint, titulo, descricao, mensagem, rec_tipo, rec_data_hora::timestamp, rec_hora::time, rec_dia_semana,
  rec_dia_mes::integer, antecedencia_min::integer, contexto_md, participantes_json::jsonb,
  pg_temp.instante(proxima_ocorrencia), pg_temp.instante(proximo_disparo), ativo = '1', pg_temp.instante(criado_em)
FROM s_lembrete;

-- Disparos de lembretes que ja foram apagados (sem FK no SQLite) ficam de fora: no Postgres ha FK.
INSERT INTO disparo (id, lembrete_id, ocorrencia, enviado_em, status, detalhe)
SELECT id::bigint, lembrete_id::bigint, pg_temp.instante(ocorrencia), pg_temp.instante(enviado_em), status, detalhe
FROM s_disparo
WHERE lembrete_id::bigint IN (SELECT id FROM lembrete);

INSERT INTO squad (id, slug, nome, ordem, arquivado)
SELECT id::bigint, slug, nome, ordem::integer, arquivado = '1' FROM s_squad;

INSERT INTO projeto (id, squad_id, slug, nome, descricao, contexto_md, arquivado)
SELECT id::bigint, squad_id::bigint, slug, nome, descricao, contexto_md, arquivado = '1' FROM s_projeto;

INSERT INTO tarefa (id, squad_id, projeto_id, titulo, descricao, status, motivo_bloqueio, prioridade, tags, link,
  ordem, criada_em, atualizada_em, concluida_em)
SELECT id::bigint, squad_id::bigint, projeto_id::bigint, titulo, descricao, status, motivo_bloqueio, prioridade,
  tags_json::jsonb, link, ordem::double precision, pg_temp.instante(criada_em), pg_temp.instante(atualizada_em),
  pg_temp.instante(concluida_em)
FROM s_tarefa;

-- 4. Sequencias continuam depois do maior id de cada tabela (saida escondida: so interessa a conferencia).
\o /dev/null
SELECT setval(pg_get_serial_sequence('lembrete', 'id'), coalesce(max(id), 1), max(id) IS NOT NULL) FROM lembrete;
SELECT setval(pg_get_serial_sequence('disparo', 'id'), coalesce(max(id), 1), max(id) IS NOT NULL) FROM disparo;
SELECT setval(pg_get_serial_sequence('squad', 'id'), coalesce(max(id), 1), max(id) IS NOT NULL) FROM squad;
SELECT setval(pg_get_serial_sequence('projeto', 'id'), coalesce(max(id), 1), max(id) IS NOT NULL) FROM projeto;
SELECT setval(pg_get_serial_sequence('tarefa', 'id'), coalesce(max(id), 1), max(id) IS NOT NULL) FROM tarefa;
\o

-- 5. Conferencia: linhas no SQLite x no Postgres (disparo pode ter menos: os orfaos ficaram de fora).
SELECT 'lembrete' AS tabela, (SELECT count(*) FROM s_lembrete) AS sqlite, (SELECT count(*) FROM lembrete) AS postgres
UNION ALL SELECT 'disparo', (SELECT count(*) FROM s_disparo), (SELECT count(*) FROM disparo)
UNION ALL SELECT 'squad',   (SELECT count(*) FROM s_squad),   (SELECT count(*) FROM squad)
UNION ALL SELECT 'projeto', (SELECT count(*) FROM s_projeto), (SELECT count(*) FROM projeto)
UNION ALL SELECT 'tarefa',  (SELECT count(*) FROM s_tarefa),  (SELECT count(*) FROM tarefa);
