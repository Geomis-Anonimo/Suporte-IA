#!/usr/bin/env bash
# Cria um token pessoal de acesso (90 dias) para a conta ACESSO_EMAIL_INICIAL e grava em CLAUDE_API_TOKEN no .env
# da raiz CLAUDE/, sem exibir o valor. Uso (Git Bash, com o compose no ar): bash app/api/scripts/criar-token.sh [nome]
# Para trocar o token (vencido ou vazado): rode de novo e revogue o antigo em GET/DELETE /api/conta/tokens.
set -euo pipefail
cd "$(dirname "$0")/../../.."
[ -f .env ] || { echo "Nao achei o .env na raiz" >&2; exit 1; }

saida="$(docker compose run --rm --no-deps -T api --spring.profiles.active=criar-token --token.nome="${1:-claude-code}" 2>/dev/null || true)"
token="$(printf '%s\n' "$saida" | sed -n 's/^TOKEN_PESSOAL=\(pat_[A-Za-z0-9_-]*\)$/\1/p' | tail -1)"
[ -n "$token" ] || { echo "Nao consegui criar o token. Veja o erro com: docker compose run --rm api --spring.profiles.active=criar-token" >&2; exit 1; }

if grep -q '^CLAUDE_API_TOKEN=' .env; then
  sed -i "s|^CLAUDE_API_TOKEN=.*|CLAUDE_API_TOKEN=${token}|" .env
else
  printf '\nCLAUDE_API_TOKEN=%s\n' "$token" >> .env
fi
echo "Token pessoal criado e gravado em CLAUDE_API_TOKEN no .env (vale 90 dias)."
