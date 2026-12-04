#!/usr/bin/env bash
# Migracao unica: app/api/data/api.db (SQLite) -> Postgres do docker-compose (container "postgres").
# Uso, na pasta app/api (Git Bash no Windows):  bash migracao/migrar-sqlite-para-postgres.sh
# Pre-requisitos: "docker compose up -d" ja rodou e a api subiu uma vez (o Flyway criou as tabelas).
# O api.db so e lido (montado somente leitura) e NAO e apagado: fica como backup ate a conferencia.
set -euo pipefail

cd "$(dirname "$0")/.."
banco="data/api.db"
[ -f "$banco" ] || { echo "Nao achei $banco" >&2; exit 1; }

# Docker no Windows precisa do caminho no formato C:/...; no Linux/macOS, o normal.
pasta_dados="$(cd data && (pwd -W 2>/dev/null || pwd))"
csv="$(mktemp -d)"
pasta_csv="$(cd "$csv" && (pwd -W 2>/dev/null || pwd))"

echo "1/3 Exportando as tabelas do SQLite para CSV..."
MSYS_NO_PATHCONV=1 docker run --rm \
  -v "$pasta_dados:/dados:ro" -v "$pasta_csv:/saida" alpine:3.20 sh -c '
    apk add -q sqlite >/dev/null
    for t in lembrete disparo squad projeto tarefa; do
      sqlite3 -readonly -header -csv -cmd ".nullvalue \\N" /dados/api.db "SELECT * FROM $t ORDER BY id" > /saida/$t.csv
    done'

echo "2/3 Copiando os CSVs para o container do Postgres..."
MSYS_NO_PATHCONV=1 docker exec postgres mkdir -p /tmp/migracao-sqlite
for t in lembrete disparo squad projeto tarefa; do
  MSYS_NO_PATHCONV=1 docker cp "$pasta_csv/$t.csv" "postgres:/tmp/migracao-sqlite/$t.csv" > /dev/null
done

echo "3/3 Importando (uma transacao so; se algo falhar, nada e gravado)..."
MSYS_NO_PATHCONV=1 docker exec -i postgres sh -c 'psql -U "$POSTGRES_USER" -d api -v ON_ERROR_STOP=1 -1 -q -f -' \
  < migracao/sqlite-para-postgres.sql

# Limpeza dos CSVs (contem os dados): no container e na pasta temporaria local.
MSYS_NO_PATHCONV=1 docker exec postgres sh -c 'rm -f /tmp/migracao-sqlite/*.csv && rmdir /tmp/migracao-sqlite'
rm -f "$csv"/*.csv && rmdir "$csv"
echo "Pronto. Confira a tabela acima (sqlite x postgres) e o board/lembretes antes de aposentar o api.db."
