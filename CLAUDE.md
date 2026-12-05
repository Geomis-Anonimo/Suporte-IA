# CLAUDE.md — Base de conhecimento de projetos

Base de conhecimento pessoal: guarda o **contexto de cada projeto** (reuniões, decisões, pendências, debug) para consulta futura e uso como base RAG. As **notas ficam no banco da `api`** (módulo `docs`, PostgreSQL), acessadas pela API; o código/serviços ficam em `app/`. A antiga pasta `docs/` foi importada para o banco em 04/12/2026 e deixou de ser a fonte.

## Primeiro passo: dados do usuário (`init.json`)
Os dados pessoais **não ficam neste arquivo**. Em toda conversa, leia o [`init.json`](init.json) da raiz (ignorado pelo git) e use:
- `nome` / `email` / `idioma`: quem é o usuário. Onde este arquivo diz "o usuário", é essa pessoa; trate-a pelo `nome`.
- `times.<time>.meet_fixo`: link fixo e permanente do Meet de cada time (dailies/recorrentes).
- `glossario`: siglas e nomes internos, inclusive como as transcrições costumam errá-los.

**Se `init.json` não existir** (repositório recém-clonado): copie `init.example.json` para `init.json`, peça ao usuário para preencher os campos (ou preencha com as respostas dele) e só então continue. Nunca commitar `init.json`, `.env` nem exportações de notas.

## Acesso à API (token pessoal)
Toda rota da `api` exige login. O Claude usa um **token pessoal** (conta do usuário, 90 dias, revogável), guardado no `.env` da raiz como `CLAUDE_API_TOKEN`. **Nunca exibir, copiar para notas, tarefas, commits ou logs.**
```bash
TOKEN=$(grep -m1 '^CLAUDE_API_TOKEN=' .env | cut -d= -f2-)
curl -s -H "Authorization: Bearer $TOKEN" http://127.0.0.1:8080/api/tarefas
```
- **401:** token vencido ou revogado. Avisar o usuário e sugerir `bash app/api/scripts/criar-token.sh` (cria outro e grava no `.env` sem exibir).
- **403** em `/api/admin/**`, trocar senha, criar token e excluir conta: essas ações exigem login com senha (PWA), não token pessoal.
- Cada usuário só enxerga os próprios dados; o token é da conta do usuário dono desta base.

## Estrutura
```
CLAUDE/
├── CLAUDE.md                      # este arquivo (genérico, versionado)
├── init.json / init.example.json  # dados do usuário (o real é local); o exemplo é o modelo
├── docker-compose.yml             # serviços (postgres, api); .env.example -> .env
├── app/                           # todo o código
│   ├── api/                       # API Spring Boot + PostgreSQL (Flyway/JPA), multi-módulo (shared, lembretes, tarefas, docs), ver README
│   ├── pwa/                       # a interface (PWA em Next.js com BFF), ver README
│   └── interface-grafica/         # app desktop JavaFX antigo (sem login; parou de funcionar com a api atual), a remover
└── prompts/                       # prompts/especificações aprovados antes de desenvolver
```

**Caminho das notas** (cada nota tem um `caminho`, no padrão da antiga pasta; tipo, time, projeto e data saem dele):
```
<time>/dailies/AAAA-MM-DD-daily.md                       daily (o <time> em minúsculas, hífens: guardian, tela-web)
<time>/alinhamento/...                                    inventário de sistemas + atas com a gerência
<time>/projects/<projeto>/README.md                       visão geral e estado atual do projeto
<time>/projects/<projeto>/reunioes/AAAA-MM-DD-<assunto>.md  ata
<time>/projects/<projeto>/fluxo-<assunto>.md              fluxo documentado
```
Anexos (HTML/PDF originais recebidos) ficam ligados à nota, não ao caminho.

## Notas (módulo `docs` da `api`)
Rotas e exemplos em [app/api/README.md](app/api/README.md), seção "Módulo docs". Regras para o Claude:
- **Buscar antes de criar**, para não duplicar: `GET /api/docs?busca=<palavras>` (sem acento, por relevância, com trecho) ou com filtros `squad`, `projeto`, `tipo`, `tag`. Visão geral: `GET /api/docs/arvore`.
- **Ler:** `GET /api/docs/{id}` ou `GET /api/docs/por-caminho?caminho=...` (os links de tarefas e lembretes são caminhos).
- **Criar:** `POST /api/docs` `{caminho, conteudoMd, tags}`. O título é o primeiro `# título` do Markdown.
- **Editar:** `PUT /api/docs/{id}` `{conteudoMd, tags?, caminho?, versao}` com a `versao` que você acabou de ler. Se der **409**, a nota mudou: leia de novo e reaplique a mudança (nunca sobrescreva às cegas). Cada edição guarda a anterior no histórico (`/versoes`).
- **Excluir** é ir para a lixeira (`DELETE`), sempre restaurável. Só excluir quando o usuário pedir.
- **Acentos (Windows/Git Bash):** corpo JSON de um **arquivo UTF-8** (`curl --data-binary @arquivo.json -H "Content-Type: application/json; charset=utf-8"`), nunca `-d '...'` inline. Apague o arquivo temporário depois.
- A API **recusa nota com token/chave/webhook** (400, dizendo o tipo e a linha): tire o segredo e registre só o nome da variável.
- **Backup legível:** `GET /api/docs/exportar` gera um `.zip` com a estrutura de pastas (contém dados: não versionar).

## Convenções
- Idioma: o de `init.json` (padrão português BR). Caminhos em minúsculas, sem acentos, com hífens.
- Cada reunião: data/participantes, contexto, decisões, testes, pendências (checklist), dicas de debug.
- Ao adicionar uma reunião, **atualizar o "Estado atual"** do README do projeto (`PUT` na nota). O índice é automático (`/api/docs/arvore`): não manter listas à mão.
- **Dailies:** quando o usuário enviar a transcrição de uma daily, criar a nota `<time>/dailies/AAAA-MM-DD-daily.md` (participantes, resumo, impedimentos por pessoa, assuntos, pendências), criar tarefas no board para as pendências do usuário (ver "Board de tarefas") e, se o assunto pertencer a um projeto, atualizar o README dele.
- Transcrições automáticas são ruidosas: marcar inferências incertas com **(?)** e não inventar detalhes.
- **Nunca gravar segredos** (tokens, secrets, senhas, valores de .env, URLs de webhook) em notas, tarefas ou arquivos versionados. Registrar só o nome da variável e o que ela faz.
- Seções curtas e autocontidas, pensadas para busca (títulos descritivos, termos exatos como nomes de serviços, rotas, variáveis e códigos de erro).

## Glossário
Está em `init.json` → `glossario`. Ao ver um termo desconhecido numa transcrição, consulte-o antes de supor; se descobrir um termo novo, proponha acrescentá-lo lá.

## Board de tarefas (módulo `tarefas` da `api`; manter atualizado)
Os afazeres do usuário ficam no **board de tarefas** da API local (`http://127.0.0.1:8080`), no estilo Azure Boards: **Squad** (time; slug = `<time>` do caminho das notas) → **Projeto** (slug = `<projeto>` de `<time>/projects/<projeto>/`; opcional) → **Tarefa**. As colunas são `A_FAZER`, `FAZENDO`, `BLOQUEADO` (exige `motivoBloqueio`) e `FEITO`. Rotas e exemplos estão em [app/api/README.md](app/api/README.md), na seção "Módulo tarefas".

Regras para o Claude, em toda conversa:
- **Criar uma tarefa sempre que identificar algo que o usuário precisa fazer depois** (pendência de reunião ou daily, pedido de terceiros, algo dito por ele como "preciso...", "depois eu..."). Não esperar pedido. **Avisar na resposta** com o título curto e o squad/projeto.
- **Antes de criar, buscar** para não duplicar: `GET /api/tarefas?squadId=<id>&busca=<palavras>`. Se existir, atualizar em vez de criar. Respeitar o estado atual: se o usuário reabriu ou moveu um card, não desfazer.
- **Squad e projeto** saem do assunto (o caminho da nota). IDs: `GET /api/squads` e `GET /api/projetos?squadId=<id>`. Se o projeto tem notas mas não está no board, criar antes (`POST /api/projetos` com `slug` = `<projeto>` e `contextoMd` = `<time>/projects/<slug>/README.md`). Se a pendência não é de projeto nenhum, criar sem `projetoId` (aparece em "Sem projeto"). Se o time ainda não existe como squad, criar o squad (`slug` = `<time>`).
- **Campos:**
  - `titulo` curto e acionável;
  - detalhes em `descricao`;
  - `link` = o caminho da ata ou daily de origem (ou a URL do PR/card);
  - `tags`: `daily` ou `reuniao` conforme a origem, mais outras úteis (`gmud`, `bug`…);
  - `prioridade` `ALTA` só quando houver urgência explícita.
- **Mover** com `POST /api/tarefas/{id}/mover` `{"status": ...}`:
  - para `FEITO` quando o usuário disser que fez;
  - para `BLOQUEADO`, com `motivoBloqueio`, quando ele disser que está esperando alguém;
  - para `FAZENDO` quando ele começar.

  Avisar o usuário em todos os casos.
- **Acentos:** mesma regra das notas (corpo JSON de arquivo UTF-8).
- Nunca colocar segredos em título, descrição ou link. Pendências das atas continuam registradas também na ata; a tarefa é o lembrete.
- Se a API não responder, avisar e sugerir `docker compose up -d` na raiz.

## Reuniões confirmadas (agenda)
Sempre que o usuário confirmar uma reunião (data e horário): criar o evento no **Google Agenda** com link do **Meet**, e devolver a ele o link e o e-mail/convite. Se a sessão não tiver ferramenta de Google Agenda conectada, **dizer isso** e entregar o link de criação pré-preenchido (calendar.google.com/calendar/render?action=TEMPLATE...) e o texto do convite; nunca afirmar que agendou sem confirmação da ferramenta. Registrar também a tarefa no board (ver "Board de tarefas").

**Dailies / reuniões recorrentes do time: usar o link FIXO, nunca gerar um Meet novo.** O link permanente de cada time está em `init.json` → `times.<time>.meet_fixo` (e repetido na linha "Link (fixo, permanente)" da nota `<time>/dailies/README.md`). Ao criar/atualizar o evento no Google Agenda: passar `googleMeetUrl` = esse link (e **não** usar `addGoogleMeetUrl`, que cria um link aleatório); colocar o mesmo link também na descrição do convite. Depois de criar, conferir (`get_event`) se o link do evento é o fixo; se vier diferente, corrigir com `update_event` (`googleMeetUrl`). Se o evento já foi enviado com link aleatório, atualizar com o link fixo e avisar o usuário.

## Contatos (e-mails)
E-mails dos times ficam na API: `GET /api/contatos?grupo=<time>` (CRUD em `/api/contatos`). Ao agendar reunião/convidar, usar essa lista. **Se algum participante novo (ou sem e-mail cadastrado) entrar numa reunião, perguntar ao usuário se ele tem o e-mail e avisá-lo** de que falta; ao receber, cadastrar (`POST /api/contatos`). Nomes deduzidos do prefixo do e-mail ficam marcados com **(?)** até o usuário confirmar. São dados pessoais: não enviar a serviços externos além do convite de agenda.

## Lembretes (módulo `lembretes` da `api`)
Para "me lembra toda quinta..." ou "marquei reunião sexta 15h", use a API local descrita em [app/api/README.md](app/api/README.md) (rotas `/api/lembretes`): ela avisa por DM do bot do Discord (para quem vinculou o Discord no Perfil da PWA). **A API não usa IA nem chave de API: o texto do aviso é escrito por você (Claude), ao cadastrar.**

Regras para o Claude:
- **Ao cadastrar:** antes do `POST /api/lembretes`, reúna o contexto do assunto nas notas (busca na API: README do projeto, atas, dailies) e na sessão atual; escreva o campo `mensagem` em linguagem natural e humana (o que será abordado, pendências, quem participa, o que o usuário ficou de ver), preencha `participantes` e `contextoMd` (caminho da nota principal). Confirme ao usuário o horário do aviso (`proximoDisparo`).
- **Manter atualizado:** sempre que entrar informação nova sobre um assunto (nova daily/ata, mudança de escopo, algo que o usuário ficou de ver), liste os lembretes ativos (`GET /api/lembretes?ativo=true`), localize os ligados ao assunto/projeto (mesmo `contextoMd` ou título) e substitua por uma versão atualizada com `PUT /api/lembretes/{id}` (equivale a apagar e salvar de novo, mantendo o id). Avise o usuário do que mudou. Se o assunto foi resolvido/encerrado, ofereça `DELETE`.
- Se a API não responder em `http://127.0.0.1:8080`, avise e sugira `docker compose up -d` na raiz. Nunca grave o token do bot (`DISCORD_BOT_TOKEN`) em notas.

## Projetos
Visão de todos os times, projetos e notas: `GET /api/docs/arvore`. O README de cada projeto é a nota `<time>/projects/<projeto>/README.md`.
