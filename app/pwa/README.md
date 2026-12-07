# pwa

A interface do Geomis: app web instalável no celular ("Adicionar à tela inicial") e usável no navegador do computador. É o **único front** do sistema. Next.js 16 (App Router) + TypeScript, sem biblioteca de componentes.

Spec: [prompts/geomis-agent.md §9, §9.1, §9.4](../../prompts/geomis-agent.md).

## Como funciona (BFF)
```
Navegador ──HTTPS──> Next.js (telas + BFF) ──rede interna──> api (Java)
            cookie __Host-geomis_sessao          X-Servico-Token + Authorization: Bearer <sessão> + X-Ip-Cliente
```
- **Só o servidor do Next fala com a api.** O cliente da api é `lib/api.ts` (`import "server-only"`: o build quebra se alguém tentar usá-lo no navegador). O endereço da api e o token de serviço nunca chegam ao navegador; `npm run conferir-segredos` confere isso depois do build.
- **Sessão:** o cookie guarda só o token opaco que a api criou, com `HttpOnly`, `Secure`, `SameSite=Strict` e prefixo `__Host-` (sem `Domain`, `Path=/`). A validade (inatividade, revogação) é controlada pela api a cada chamada; sessão vencida leva para `/entrar`.
- **Login:** e-mail e senha, depois o código de 6 dígitos do e-mail (o desafio fica num cookie HttpOnly de 10 minutos, nunca na URL). "Confiar neste aparelho" grava o cookie `__Host-geomis_aparelho` (30 dias). Não existe "cadastre-se": contas são criadas pelo admin. "Primeiro acesso" também serve para "esqueci a senha".
- **Mutações por Server Actions** (`"use server"`): o Next já confere a origem (CSRF). Cada ação confere a sessão de novo, porque também pode ser chamada por um POST direto.
- **Nada é cacheado entre usuários:** `cacheComponents`/PPR desligados e toda página renderizada por requisição.

## Segurança (`proxy.ts` e `next.config.ts`)
- **CSP com nonce novo a cada requisição** (`script-src 'self' 'nonce-…' 'strict-dynamic'`, `style-src` com nonce, `frame-ancestors 'none'`, `form-action 'self'`). Por isso não há `style=""` inline nas telas: use classes do `globals.css`.
- **Cabeçalhos:** `X-Frame-Options: DENY`, `nosniff`, `Referrer-Policy`, `Permissions-Policy`, HSTS e sem `X-Powered-By`.
- **Sem login, só as telas de entrada abrem.**
- **Limite de requisições** por sessão (ou por IP, sem sessão): 120/min no geral, 20/min de mensagens para o agente e 10/min nas telas de entrada; estourou, 429. É em memória (vale com 1 réplica); o Ingress limita por IP antes. A escada de espera do login continua na api.
- **IP do cliente:** só é lido do cabeçalho que o proxy da frente escreve (`CABECALHO_IP`); vazio, não confia em cabeçalho nenhum.
- **Service worker** (`public/sw.js`): guarda só ícones. Nunca guarda páginas, respostas da api ou conversas.
- **Texto do modelo é mostrado como texto puro**, nunca como HTML.

## Variáveis de ambiente (só no servidor; lidas na hora, não no build)
| Variável | O que é |
|---|---|
| `API_URL` | endereço interno da api (compose: `http://api:8080`) |
| `SERVICO_TOKEN` | o mesmo da api; obrigatório em produção (lá a api exige) |
| `CABECALHO_IP` | `cf-connecting-ip` (Cloudflare Tunnel) ou `x-forwarded-for` (Ingress); vazio localmente |

## Como rodar
- **Com o resto (recomendado):** na raiz `CLAUDE/`, `docker compose up -d --build`. A PWA fica em `http://127.0.0.1:3000`.
- **Desenvolvimento:** `npm install` e `API_URL=http://127.0.0.1:8080 npm run dev` (a api precisa estar no ar).
- **Conferências:** `npm run lint`, `npm run build` e, depois do build, `API_URL=… SERVICO_TOKEN=… npm run conferir-segredos`.
- **Celular (local):** pelo Cloudflare Tunnel com regra de acesso (spec §9.1), com `CABECALHO_IP=cf-connecting-ip`. A PWA só instala por HTTPS.

## Telas
| Tela | Rota | Situação |
|---|---|---|
| Entrar, código, primeiro acesso | `/entrar`, `/entrar/codigo`, `/primeiro-acesso` | pronta |
| Conversa (inicial) | `/conversa` | pronta (sem streaming ainda) |
| Tarefas | `/tarefas?squad=` | pronta: board por squad (Feito dos últimos 14 dias), criar tarefa e squad, mover pelo cartão (sem arrastar ainda) |
| Lembretes | `/lembretes` | pronta: listar, criar (única, diária, semanal, mensal), testar envio, excluir |
| Notas | `/notas`, `/notas?q=`, `/notas/{id}` | pronta: busca, árvore, ver, editar (com versão: 409 se mudou), lixeira, criar |
| Canais | `/canais` | pronta: WhatsApp (conectar por QR, desconectar, grupo do Geomis, monitorados com pausar/modo/remover, palavras-chave); o Discord fica no Perfil |
| Conexão | `/conexao` | pronta: provedores (OpenRouter, Anthropic, OpenAI, Gemini e personalizado), chave cifrada, modelo (lista do provedor), testar, ativar |
| Perfil | `/perfil` | pronta: trocar senha, sessões, aparelhos confiáveis, tokens pessoais (valor mostrado uma vez), vincular o Discord, excluir conta (lógica) |
| Usuários (admin) | `/usuarios` | pronta: criar, ativar/desativar, zerar tentativas, encerrar sessões, IPs bloqueados. Exige login com senha (token pessoal não administra) |

Ainda faltam: streaming na Conversa, "Entrar com OpenRouter" (OAuth PKCE), arrastar cartões e "baixar meus dados".

## Estrutura
```
proxy.ts                 limite, exige login, CSP com nonce
next.config.ts           standalone, cabecalhos de seguranca, sem cache entre usuarios
lib/api.ts               cliente da api (server-only)
lib/sessao.ts            cookies da sessao e api() como o usuario logado (server-only)
lib/cliente.ts           nomes dos cookies e IP do cliente (usado pelo proxy e pela sessao)
lib/tipos.ts             formatos das respostas da api
app/(entrada)/           telas de login + acoes.ts (Server Actions)
app/(app)/               telas logadas (layout confere a sessao na api); cada tela com seu acoes.ts
lib/acao.ts              executar() das Server Actions (erro da api vira mensagem) e leitura do formulario
lib/formato.ts           datas e nomes de status
components/              Menu, Chat, Formularios, FormAcao (form + Server Action), CartaoTarefa, FormLembrete,
                         FormProvedor, FormQr, RegistrarServiceWorker
public/sw.js             service worker (so icones)
```

### Como adicionar uma tela
1. Crie `app/(app)/<rota>/page.tsx` (Server Component) e leia dados com `api<T>(caminho)` de `lib/sessao.ts`.
2. Mutações: um `acoes.ts` com `"use server"`, validando a entrada com `zod` e chamando `api()`.
3. Partes interativas em `components/` com `"use client"`; nada de `style=""` inline (CSP).
4. Inclua o item no `components/Menu.tsx`.
