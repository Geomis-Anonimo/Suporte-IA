# api

API da base CLAUDE, organizada como **monolito modular**: cada domínio é um módulo Maven independente, e todos rodam juntos num único Spring Boot, num único container e num único banco **PostgreSQL**. Módulos de domínio: **lembretes**, **tarefas** (board estilo Azure, [seção abaixo](#módulo-tarefas)), **docs** (notas de projeto, anexos e contatos, [seção abaixo](#módulo-docs)) **acesso** (login, contas e a segurança HTTP, [seção abaixo](#módulo-acesso)) e **agente** (provedores de IA e o proxy de saída, [seção abaixo](#módulo-agente)). **Toda rota exige login, e cada usuário só enxerga os próprios dados.** No módulo **lembretes**, você pede ao Claude para anotar uma reunião ou rotina, a API registra e **avisa por DM do bot do Discord** no horário combinado, com um texto em linguagem natural, os participantes e o `.md` de contexto. Spring Boot 3.5, PostgreSQL + Flyway + Spring Data JPA, arquitetura hexagonal em cada módulo, roda em Docker (não precisa de Java instalado).

## Módulos
```
app/api/
  pom.xml          # pai (packaging pom): lista os módulos e as versões
  shared/          # api-shared: o que todo módulo usa
                   #   core/      DadosInvalidosException, RecursoNaoEncontradoException
                   #   core/port/ RelogioPort (agora + fuso), NotificadorPort (avisar um usuario),
                   #              UsuarioAtualPort, ComoUsuarioPort (bot rodar como o usuario)
                   #   core/seguranca/ DetectorDeSegredos (tokens/chaves de formato conhecido; nunca devolve o valor)
                   #   infra/     SharedConfig (beans de relógio e detector)
                   #   presentation/ApiExceptionHandler  -> erros viram {"erro": "..."} (400/404/502)
  lembretes/       # api-lembretes: domínio de lembretes (rotas /api/lembretes)
                   #   resources/db/migration/V202612031000__lembretes_inicial.sql -> lembrete, disparo
  tarefas/         # api-tarefas: board de tarefas (rotas /api/squads, /api/projetos, /api/tarefas)
                   #   resources/db/migration/V202612031010__tarefas_inicial.sql   -> squad, projeto, tarefa
  docs/            # api-docs: notas de projeto (rotas /api/docs, /api/anexos, /api/contatos)
                   #   resources/db/migration/V202612041000__docs_inicial.sql      -> documento, documento_versao, anexo, contato
  acesso/          # api-acesso: usuarios, login, sessoes, tokens pessoais, admin (rotas /api/acesso, /api/conta, /api/admin)
                   #   e a seguranca HTTP de toda a api (Spring Security); implementa o UsuarioAtualPort do shared
  agente/          # api-agente: provedores de IA (OpenRouter, Anthropic, OpenAI, Gemini e compativeis com OpenAI) e o proxy de saida (rotas /api/agente)
  bootstrap/       # api-bootstrap: ApiApplication + application.properties; gera o api.jar
  scripts/         # criar-token.sh: token pessoal do Claude Code, gravado no .env sem exibir
```
Regras dos módulos:
- **Um módulo de domínio depende só de `shared`, nunca de outro domínio.** O Maven garante isso: um módulo não enxerga as classes de outro sem declarar a dependência no `pom.xml`.
- **Cada módulo é dono das próprias tabelas.** As migrações Flyway ficam em `src/main/resources/db/migration/` do módulo e são aplicadas na subida (o Flyway acha as de todos os módulos no classpath). Detalhes em [Banco](#banco-postgresql).
- **Cada módulo tem o próprio `@Configuration`** em `infra/config/`. O `bootstrap` encontra todos pelo component scan a partir de `dev.api`.
- **Isolamento por usuário:** toda tabela de dados tem `usuario_id`, e os adaptadores de persistência filtram **toda** consulta pelo usuário da sessão (`UsuarioAtualPort`, do `shared`; quem o implementa é o `acesso`). O dono nunca vem de um campo da requisição; recurso de outro usuário responde 404. Sem usuário autenticado, o adaptador falha em vez de devolver dados. A exceção explícita é o agendador de lembretes (processo do sistema), que usa dois métodos globais e documentados.
- **Propriedades:** as comuns usam o prefixo `api.*` (`api.fuso`) e as de cada módulo usam o nome dele (`lembretes.*`).

### Como criar um módulo novo (ex.: `tarefas`)
1. Crie a pasta `app/api/tarefas/` com um `pom.xml` (artifactId `api-tarefas`, pai `api-parent`, dependência de `api-shared`, como em `lembretes/pom.xml`).
2. Crie o código em `dev.api.tarefas.{core,infra,presentation}` e a primeira migração em `src/main/resources/db/migration/V<AAAAMMDDHHmm>__tarefas_inicial.sql`. A persistência segue o padrão `XEntity` (espelho da tabela, com `de()`/`paraDominio()`) + `XJpaRepository` (Spring Data) + `JpaXRepository` (implementa a porta do core).
3. Inclua `<module>tarefas</module>` e a versão de `api-tarefas` no `pom.xml` pai, e adicione a dependência no `bootstrap/pom.xml`.
4. No `Dockerfile`, inclua as linhas `COPY tarefas/pom.xml tarefas/` e `COPY tarefas/src tarefas/src`.

## Como subir
O `docker-compose.yml` fica na **raiz `CLAUDE/`** e é compartilhado: serviços novos entram nele como novos `services:`.
1. Na raiz `CLAUDE/`, copie `.env.example` para `.env` e preencha `DB_USUARIO`, `DB_SENHA` (longa e aleatória: `openssl rand -hex 32`), `DISCORD_BOT_TOKEN` (opcional; ver [Bot do Discord](#bot-do-discord-apiagentediscord)), `ACESSO_EMAIL_INICIAL`/`ACESSO_NOME_INICIAL` (sua conta ADMIN) e, para receber os códigos de login, `SMTP_*` (Gmail com senha de app).
2. Na raiz `CLAUDE/`, rode `docker compose up -d --build`. Sobe o `postgres` e, quando ele estiver saudável, a `api`. Na primeira subida a api cria a conta ADMIN (id 1) **sem senha**.
3. A API fica em `http://127.0.0.1:8080` (só acessível na própria máquina). Logs: `docker logs -f api`.
4. **Acesso do Claude Code:** `bash app/api/scripts/criar-token.sh` cria um token pessoal da sua conta e grava em `CLAUDE_API_TOKEN` no `.env`, sem exibir.
5. **Sua senha:** com o SMTP configurado, faça o primeiro acesso (`POST /api/acesso/primeiro-acesso` e `POST /api/acesso/definir-senha`; na PWA, a tela "Primeiro acesso").

- **Banco:** PostgreSQL ([seção abaixo](#banco-postgresql)). Local é só para desenvolvimento e testes; em produção a api recebe `DB_URL`, `DB_USUARIO` e `DB_SENHA` do ambiente (Secret do Kubernetes).
- **Sem IA e sem chave de API:** quem escreve o texto do aviso é o Claude da sessão (VS Code), ao cadastrar. A API só guarda e envia. O container também não lê arquivos: `contextoMd` é só uma referência exibida no aviso.
- **Só funciona com o Docker e o PC ligados.** Com `restart: unless-stopped`, o container volta sozinho quando o Docker sobe.
- **Testes (sem Java local),** rodados em `app/api/`. Os testes de banco usam um **Postgres real via Testcontainers**, então o container do Maven precisa do socket do Docker:
  ```bash
  # Git Bash no Windows (no PowerShell, troque "$(pwd -W)" por "${PWD}" e tire o MSYS_NO_PATHCONV=1)
  MSYS_NO_PATHCONV=1 docker run --rm -v "$(pwd -W):/app" -v lembretes-m2:/root/.m2 \
    -v /var/run/docker.sock:/var/run/docker.sock -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal \
    -w /app maven:3.9.9-eclipse-temurin-17 mvn -B test
  ```
  Inclui `ApiApplicationTest`, que sobe a aplicação inteira e confere se o Flyway aplicou as migrações de todos os módulos, se os índices existem e se **toda chave estrangeira tem índice**.

## Banco (PostgreSQL)
- **Quem cria e altera tabelas é só o Flyway.** O Hibernate roda com `ddl-auto=validate`: se uma entidade não bater com a tabela, a api não sobe.
- **Migrações:** `V<AAAAMMDDHHmm>__<modulo>_<assunto>.sql`, em `db/migration/` de cada módulo. A versão em data e hora evita colisão entre módulos. **Migração aplicada nunca é editada:** mudança é sempre um arquivo novo.
- **Índices:** toda FK tem índice; índice parcial para o subconjunto consultado o tempo todo (ex.: lembretes ativos com disparo). A varredura completa está em [prompts/api-postgres.md §4.1](../../prompts/api-postgres.md).
- **Segurança:** credenciais só por variável de ambiente (sem valor padrão: se faltar, a api não sobe); consultas só por JPA/JPQL com parâmetros, nada concatenado em SQL; `show-sql` desligado; erro de integridade do banco vira `409` com mensagem fixa, sem detalhes do SQL; local, a porta `5432` só em `127.0.0.1`.
- **Backup:** `docker exec postgres sh -c 'pg_dump -U "$POSTGRES_USER" -Fc api' > backup-api.dump` (o arquivo contém os dados: guarde fora do repositório). Restaurar: `pg_restore`.
- **Abrir no DBeaver (local):** host `127.0.0.1`, porta `5432`, banco `api`, usuário e senha do `.env`.

**Origem dos dados:** os dados do SQLite antigo foram migrados em 04/12/2026 por um script de uso único (ids mantidos, conferido campo a campo), removido depois; está no histórico do git (commit `9cccda1`).

**Levar os dados para a produção:** suba a api lá uma vez (o Flyway cria as tabelas e a conta ADMIN id 1, com o mesmo `ACESSO_EMAIL_INICIAL`) e transfira **só os dados de conteúdo**. Ficam de fora o histórico do Flyway e as tabelas de acesso: em produção a conta, as sessões e os tokens são novos (a senha é definida lá, no primeiro acesso).
```bash
docker exec postgres sh -c 'pg_dump -U "$POSTGRES_USER" --data-only -Fc api \
  --exclude-table=flyway_schema_history --exclude-table=usuario --exclude-table=codigo_verificacao \
  --exclude-table=escada_tentativas --exclude-table=ip_bloqueado --exclude-table=sessao \
  --exclude-table=aparelho_confiavel --exclude-table=token_pessoal --exclude-table=acesso_log' > dados-api.dump
pg_restore -h <host> -U <usuario> -d <banco> --data-only dados-api.dump    # no banco de produção, ainda sem conteúdo
```
Os dados chegam com `usuario_id = 1`, que é o ADMIN de lá. Apague o `dados-api.dump` depois (contém os dados).

## Módulo lembretes

### Como o aviso funciona
- Job a cada 60 s procura lembretes cujo disparo (`ocorrência − antecedência`) está a até **1 min** de acontecer. Com antecedência padrão de 5 min, o aviso sai quando faltam 5–6 min ("Daqui 5 min…").
- Texto do aviso: cabeçalho "⏰ Daqui N min: **título**" + `mensagem` (linguagem natural, escrita pelo Claude no cadastro) + participantes + caminho do `.md` de contexto. Sem `mensagem`, usa a `descricao`.
- O aviso vai por **DM do bot do Discord** para o dono do lembrete (quem vinculou o Discord no Perfil; ver [Bot do Discord](#bot-do-discord-apiagentediscord)).
- Discord fora do ar (ou dono sem Discord vinculado): o lembrete continua pendente e tenta de novo no minuto seguinte, até 10 min após o horário; depois é descartado (`EXPIRADO` na tabela `disparo`).
- Única encerra após avisar; recorrentes calculam a próxima ocorrência. Fuso: `America/Sao_Paulo`.

### Rotas
| Método | Rota | Descrição |
|---|---|---|
| POST | `/api/lembretes` | cria |
| GET | `/api/lembretes?ativo=true` | lista |
| GET | `/api/lembretes/{id}` | detalhe |
| PUT | `/api/lembretes/{id}` | substitui (recalcula próxima ocorrência) |
| DELETE | `/api/lembretes/{id}` | remove |
| POST | `/api/lembretes/{id}/testar` | envia o aviso agora, sem alterar o lembrete |

Corpo (POST/PUT). `antecedenciaMin` omitido = 5. Campos exigidos em `recorrencia`: `UNICA` → `dataHora`; `DIARIA` → `hora`; `SEMANAL` → `diaSemana` (`MONDAY`…`SUNDAY`) + `hora`; `MENSAL` → `diaMes` + `hora`.

```json
{
  "titulo": "Alinhamento Projeto X",
  "descricao": "Subida para produção",
  "mensagem": "Daqui a pouco é o alinhamento da subida do Projeto X com o Mario (empresa X) e a Carla (gerente). Ficou pendente validar o webhook em produção e confirmar a data de virada.",
  "recorrencia": { "tipo": "UNICA", "dataHora": "2026-11-13T15:00:00" },
  "antecedenciaMin": 5,
  "contextoMd": "time-a/projects/projeto-x/README.md",
  "participantes": [ { "nome": "Mario", "detalhe": "empresa X" }, { "nome": "Carla", "detalhe": "gerente" } ]
}
```
```json
{ "titulo": "Reunião X", "mensagem": "Rotina semanal de quinta: ...", "recorrencia": { "tipo": "SEMANAL", "diaSemana": "THURSDAY", "hora": "09:00" } }
```
Erros: `400` (validação/data passada), `404`, `502` (Discord indisponível ou sem vínculo em `/testar`); corpo `{"erro": "..."}`.

### Arquitetura do módulo (hexagonal)
```
lembretes/src/main/java/dev/api/lembretes/
  core/                    # sem Spring Web/JDBC/HTTP; sem anotações do Spring
    domain/                # Lembrete, Recorrencia (sealed), Participante, StatusDisparo
    application/           # casos de uso + MontadorAviso; LembreteNaoEncontradoException (-> 404 via shared)
      port/                # LembreteRepository, DisparoRepository (RelogioPort e NotificadorPort vêm do shared)
  infra/
    persistence/           # LembreteEntity + LembreteJpaRepository + JpaLembreteRepository; idem Disparo
    jobs/                  # LembreteScheduler (@Scheduled) -> DispararLembretesVencidosService
    config/                # LembretesConfig: liga portas aos adaptadores
  presentation/
    controller/            # LembreteController
    dto/                   # LembreteRequest/Response, RecorrenciaDto, ParticipanteDto
```
A troca de SQLite/JDBC por Postgres/JPA foi só escrever outra implementação de `LembreteRepository`: o `core` não mudou.
Testes: `RecorrenciaTest` e `DispararLembretesVencidosServiceTest` (domínio, sem banco) e `JpaLembreteRepositoryTest` (Postgres real).

## Módulo tarefas
Board de tarefas no estilo Azure Boards. Substitui o antigo "Quadro A Fazer" (artifact). Hierarquia:
```
Squad (time, ex.: guardian)              slug = pasta docs/<time>/
 └── Projeto (ex.: guardian_whatsapp)    slug = pasta docs/<time>/projects/<projeto>/  (opcional na tarefa)
      └── Tarefa                          colunas A_FAZER, FAZENDO, BLOQUEADO, FEITO
```
A tela "Tarefas" da PWA mostra o board. O Claude cria e move tarefas por HTTP, conforme as regras no `CLAUDE.md` da raiz.

### Regras
- **`BLOQUEADO` exige `motivoBloqueio`.** Ao sair de `BLOQUEADO`, o motivo é apagado.
- **`concluidaEm`** é preenchido ao entrar em `FEITO` e apagado ao sair.
- **Projeto:** se informado, tem que ser do mesmo squad da tarefa (senão 400).
- **Arquivados:** squad ou projeto arquivado não aceita tarefas novas (400) e some das listagens, a menos que se use `?incluirArquivados=true`.
- **Excluir:** squad ou projeto com filhos não pode ser excluído (409). Arquive ou mova as tarefas antes.
- **Slug:** minúsculas, números, `-` e `_`. É único (dentro do squad, no caso de projeto); repetido dá 409.
- **Tags:** viram minúsculas, sem repetidas, até 30 caracteres e sem espaços.
- **`link`:** URL `http(s)://` ou caminho `.md` relativo a `docs/`.
- **`ordem`** é calculada pela API: tarefa nova entra no fim da coluna, e o `/mover` renumera a coluna de destino.

### Rotas
| Método | Rota | Descrição |
|---|---|---|
| GET | `/api/squads?incluirArquivados=false` | lista (ordem do menu), com `contagem` por status |
| POST / PUT | `/api/squads`, `/api/squads/{id}` | `{slug, nome, ordem?, arquivado?}` |
| DELETE | `/api/squads/{id}` | 204; 409 se tiver projetos/tarefas |
| GET | `/api/projetos?squadId=&incluirArquivados=false` | lista com `contagem` |
| POST / PUT | `/api/projetos`, `/api/projetos/{id}` | `{squadId, slug, nome, descricao?, contextoMd?, arquivado?}` |
| DELETE | `/api/projetos/{id}` | 204; 409 se tiver tarefas |
| GET | `/api/tarefas` | filtros: `squadId`, `projetoId` (`0` = sem projeto), `status` (repetível), `prioridade`, `tag`, `busca` (sem acento), `concluidasDesde` (ISO) |
| GET | `/api/tarefas/{id}` | detalhe (com `squadSlug`, `projetoSlug`, `projetoNome`) |
| POST | `/api/tarefas` | cria no fim da coluna |
| PUT | `/api/tarefas/{id}` | substitui os campos editáveis; se mudar a coluna, vai para o fim dela |
| POST | `/api/tarefas/{id}/mover` | `{status, antesDeId?, motivoBloqueio?}`: move para antes de `antesDeId` (ou para o fim) |
| DELETE | `/api/tarefas/{id}` | 204 |

Corpo da tarefa (POST/PUT). Campos calculados (`ordem` e datas) são recusados:
```json
{ "squadId": 1, "projetoId": 4, "titulo": "Validar template de cobrança na Omne",
  "descricao": "Combinado na daily: conferir variáveis do template antes da virada.",
  "status": "A_FAZER", "prioridade": "ALTA", "tags": ["daily", "omne"],
  "link": "guardian/dailies/2026-11-16-daily.md" }
```
**Acentos no Windows (Git Bash):** mande o corpo de um arquivo UTF-8, com `curl --data-binary @corpo.json -H "Content-Type: application/json; charset=utf-8"`. Com `-d '...'` inline, os acentos chegam corrompidos e a API responde 400 ("Corpo da requisicao invalido").

### Arquitetura do módulo
```
tarefas/src/main/java/dev/api/tarefas/
  core/domain/        Squad, Projeto, Tarefa (regras de status/tags/link), StatusTarefa, Prioridade, Slug, Textos
  core/application/   SquadService, ProjetoService, TarefaService (mover/ordem); Dados (comandos e visões)
    port/             SquadRepository, ProjetoRepository, TarefaRepository
  infra/persistence/  Entity + JpaRepository + adaptador JPA para Squad, Projeto e Tarefa (tags em jsonb)
  infra/config/       TarefasConfig
  presentation/       SquadController, ProjetoController, TarefaController + dto/
```
Testes: `TarefaTest` (domínio), `TarefaServiceTest` (serviços + adaptadores JPA num Postgres real) e `bootstrap/TarefasApiTest` (HTTP de ponta a ponta).

## Módulo docs
Notas de projeto (atas, dailies, READMEs, fluxos), seus anexos e os contatos dos times. Substitui a antiga pasta `docs/`: cada nota guarda o **caminho** de antes (ex.: `guardian/projects/mercado-pago/reunioes/2026-11-20-virada.md`), e os links de tarefas e lembretes continuam valendo.

### Regras
- **Caminho:** letras, números, `.`, `_`, `-` e `/`; termina em `.md`; sem `..`, sem `/` no início e sem `//`. É único.
- **Tipo, squad, projeto e data saem do caminho:** `<time>/dailies/AAAA-MM-DD-*.md` → `DAILY`; `<time>/projects/<p>/README.md` → `README`; `.../reunioes/AAAA-MM-DD-*.md` → `ATA`; `fluxo-*.md` → `FLUXO`; `<time>/alinhamento/...` → `ALINHAMENTO`; o resto → `NOTA`.
- **Título** = o primeiro `# título` do Markdown (sem ele, o nome do arquivo). **Tags** como nas tarefas.
- **Edição com versão:** o `PUT` exige a `versao` lida. Se alguém salvou antes, responde **409** e nada é sobrescrito. A versão anterior vai para o histórico, na mesma transação.
- **Exclusão é lógica** (lixeira), sempre restaurável; nada é apagado automaticamente.
- **Sem segredos:** nota (ou anexo de texto) com token, chave de API, chave privada, JWT ou URL de webhook é recusada com **400**, dizendo o tipo e a linha, nunca o valor.
- **Limites:** nota até 1 MB; anexo até 15 MB, só `pdf`, `png`, `jpg`, `jpeg`, `html`, `txt` e `json`, e o conteúdo precisa conferir com a extensão (um executável renomeado é recusado).
- **Download de anexo é sempre "baixar arquivo"** (`Content-Disposition: attachment`, `nosniff`, `CSP: sandbox`): um HTML recebido de terceiros não roda no navegador.

### Rotas
| Método | Rota | Descrição |
|---|---|---|
| GET | `/api/docs?busca=&squad=&projeto=&tipo=&tag=&limite=&pagina=` | lista **sem o conteúdo**. Com `busca`: português sem acento, por relevância, com `trecho` (termos em `**negrito**`). Sem: mais recentes primeiro. `limite` padrão 20, máximo 100 |
| GET | `/api/docs/arvore` | times → projetos → notas (substitui o antigo `INDEX.md`) |
| GET | `/api/docs/lixeira` | notas excluídas |
| GET | `/api/docs/{id}` / `/api/docs/por-caminho?caminho=` | a nota inteira, com `versao` |
| POST | `/api/docs` | `{caminho, conteudoMd, tags?}` → 201; caminho repetido → 409 |
| PUT | `/api/docs/{id}` | `{conteudoMd, tags?, caminho?, versao}` → 200; versão desatualizada → 409 |
| DELETE | `/api/docs/{id}` | vai para a lixeira → 204 |
| POST | `/api/docs/{id}/restaurar` | tira da lixeira |
| GET | `/api/docs/{id}/versoes`, `/api/docs/{id}/versoes/{v}` | histórico (a lista vem sem o conteúdo) |
| POST | `/api/docs/{id}/versoes/{v}/restaurar` | `{versao}` (a atual) → cria uma versão nova com o conteúdo antigo |
| GET / POST | `/api/docs/{id}/anexos` | lista / envia (`multipart/form-data`, campo `arquivo`) |
| GET / DELETE | `/api/anexos/{id}` | baixa / remove |
| GET | `/api/docs/exportar` | `.zip` com a estrutura da antiga pasta (notas, anexos em `<projeto>/anexos/`, `contatos.json`) |
| GET / POST / PUT / DELETE | `/api/contatos?grupo=`, `/api/contatos/{id}` | `{grupo, nome, email, obs?}`; e-mail único por grupo |

### Busca e índices
Coluna `busca` (`tsvector` gerado pelo próprio Postgres: título > tags > conteúdo) com índice GIN, na configuração `portugues_sem_acento` (`unaccent` + radical em português: "reuniao" acha "Reunião", "cancelamento" acha "cancelamentos"). A entrada da busca passa por `websearch_to_tsquery`, que aceita texto livre, `"frase"` e `-excluir` e nunca quebra. **Produção:** a extensão `unaccent` é criada pela migração (é "trusted" no PG 13+); se o usuário da api não puder, o admin roda `CREATE EXTENSION unaccent;` no banco antes.

### Origem dos dados
A antiga pasta `docs/` foi importada em 04/12/2026 por um importador de uso único (113 notas, 4 anexos e 20 contatos, 0 recusados; a exportação devolveu os 117 arquivos **idênticos byte a byte**). O importador e o script de migração do SQLite foram removidos depois (estão no histórico do git, commit `9cccda1`): a produção recebe os dados por `pg_dump --data-only` (seção "Banco").

### Arquitetura do módulo
```
docs/src/main/java/dev/api/docs/
  core/domain/        Documento, Caminho (valida e deduz tipo/squad/projeto/data), VersaoDocumento, ResumoDocumento,
                      Anexo, TipoAnexo (extensão + assinatura do arquivo), Contato, TipoDocumento
  core/application/   DocumentoService (versão, histórico, lixeira, busca, árvore), AnexoService, ContatoService
    port/             DocumentoRepository, AnexoRepository, ContatoRepository
  infra/persistence/  Entity + JpaRepository + adaptador JPA (busca em SQL nativo parametrizado; edição com trava da linha)
  infra/exportacao/   ExportadorZip
  infra/config/       DocsConfig
  presentation/       DocumentoController, AnexoController, ContatoController + dto/DocsDtos
```
Testes: `CaminhoTest`, `DocumentoTest` (domínio), `DocumentoServiceTest` e `ExportadorZipTest` (Postgres real; a exportação devolve os mesmos bytes gravados) e `bootstrap/DocsApiTest` (HTTP, cabeçalhos de segurança).

## Módulo acesso
Login, contas e a segurança HTTP de toda a api. **A regra é toda daqui:** o BFF (Next, na E2) só mostra as telas e guarda o cookie.

### Como uma requisição é autorizada (`FiltroDeAutenticacao` + `SegurancaConfig`)
1. **Token de serviço** (`X-Servico-Token`, comparado em tempo constante): prova que a chamada veio do BFF. **Exigido por padrão**; só o compose local desliga (`ACESSO_EXIGIR_SERVICO_TOKEN=false`, api em `127.0.0.1`). Ligado sem `SERVICO_TOKEN` (32+ caracteres), a api não sobe.
2. **IP do cliente:** o do cabeçalho `X-Ip-Cliente` só é aceito com o token de serviço válido; senão vale o da conexão.
3. **`Authorization: Bearer`**: sessão de login (token opaco aleatório, guardado só como SHA-256; **não é JWT**) ou token pessoal (`pat_...`). O usuário nunca vem de um campo da requisição.
4. **Regras:** públicas só as rotas do login e do primeiro acesso; `/api/admin/**` exige ADMIN **com sessão de login**; trocar senha, criar token pessoal e excluir a conta exigem sessão de login e a senha atual; o resto, qualquer usuário autenticado. Sem estado no servidor, sem CSRF (não há cookie na api), sem formulário e sem Basic.

### Login
- **Passo 1:** `POST /api/acesso/login` `{email, senha, aparelho?, pwa}` → `CODIGO_ENVIADO` (com `desafio`) ou, em aparelho confiável, `ENTROU` (com `sessao`).
- **Passo 2:** `POST /api/acesso/codigo` `{desafio, codigo, confiarAparelho, pwa}` → `{sessao, expiraEm, aparelho?}`. O código tem 6 dígitos, vale 10 min, é de uso único, aceita até 5 tentativas e está ligado ao desafio do passo 1. Reenvio: 1 por minuto e 5 por hora.
- **Sessão:** 30 min sem uso no navegador; 7 dias na PWA instalada em aparelho confiável; no máximo 30 dias. Aparelho confiável: 30 dias. `POST /api/acesso/sair` encerra.
- **Escada de espera** (por conta e por IP): 5 erros → 5 min, 10 → 30 min, 15 → 2 h **+ alerta** (DM do bot do Discord para os admins hoje; grupo do Geomis no WhatsApp na E5), 20 → 24 h, 25+ → 1 semana. Durante a espera, a tentativa é recusada **sem conferir a senha** e não sobe a escada. Login completo zera. **Só IPs são bloqueados, nunca contas.**
- **Mensagem sempre genérica** (401): "Não foi possível entrar…". E-mail inexistente gasta o mesmo tempo (bcrypt custo 12 de mentira).
- **Primeiro acesso / recuperar senha:** `POST /api/acesso/primeiro-acesso` `{email}` (responde igual exista ou não) e `POST /api/acesso/definir-senha` `{desafio, codigo, novaSenha}` (12 a 128 caracteres). Definir ou trocar a senha encerra sessões, aparelhos e tokens pessoais.
- **E-mail:** SMTP (`SMTP_HOST`, `SMTP_PORTA`, `SMTP_USUARIO`, `SMTP_SENHA`; Gmail: senha de app). Enviado em segundo plano (o tempo de resposta não revela se a conta existe); o texto leva só o código e a validade. Sem SMTP, as rotas de código respondem 503.

### Conta (`/api/conta`) e admin (`/api/admin`)
| Método | Rota | Descrição |
|---|---|---|
| GET | `/api/conta` | seus dados |
| PUT | `/api/conta/senha` | `{senhaAtual, novaSenha}` (sessão de login) |
| GET / DELETE | `/api/conta/sessoes`, `/api/conta/sessoes/{id}` | sessões abertas |
| GET / DELETE | `/api/conta/aparelhos`, `/api/conta/aparelhos/{id}` | aparelhos confiáveis |
| GET / POST / DELETE | `/api/conta/tokens`, `/api/conta/tokens/{id}` | tokens pessoais: `{senhaAtual, nome, dias ≤ 90}`; o valor vem **só** na criação |
| DELETE | `/api/conta` | `{senhaAtual}`: exclusão lógica (LGPD); os dados ficam guardados |
| GET / POST / PUT | `/api/admin/usuarios`, `/api/admin/usuarios/{id}` | `{nome, email, papel, ativo, usaChaveDoAdmin}`; conta nova sem senha + e-mail de boas-vindas |
| POST | `/api/admin/usuarios/{id}/zerar-escada`, `/encerrar-sessoes` | |
| GET | `/api/admin/usuarios/{id}/log` | auditoria da conta (`acesso_log`) |
| GET / POST / DELETE | `/api/admin/ips-bloqueados`, `/api/admin/ips-bloqueados/{ip}` | `{ip, motivo}` |

**Travas:** o admin não se desativa nem se rebaixa; sempre sobra um ADMIN ativo; o admin nunca define nem vê senha de ninguém. Conta desativada ou excluída perde o acesso na hora (inclusive tokens).

**Limpeza diária** (03:30): sessões e aparelhos vencidos, códigos com mais de 1 dia, escadas paradas há 7 dias e auditoria com mais de 1 ano.

Testes: `EscadaDeEsperaTest` (domínio), `AcessoServiceTest` (Postgres real: escada, código, aparelho, token, troca de senha, travas) e `bootstrap/SegurancaApiTest` (token de serviço, admin só com sessão, isolamento por HTTP, IP vindo do BFF).

## Módulo agente
Provedores de IA de cada usuário e o **proxy de saída**: nenhum segredo sai no conteúdo enviado ao modelo. É a base da conversa com o Geomis (E2/E3).

### Provedores (`/api/agente/provedores`)
| Método | Rota | Descrição |
|---|---|---|
| GET / POST | `/api/agente/provedores` | lista / cria `{tipo, nome, urlBase?, modelo?, limiteChamadasDia?}`. Nativos com endereço fixo: `OPENROUTER`, `ANTHROPIC` (API Messages), `OPENAI` e `GEMINI` (endpoint compatível com OpenAI do Google); `PERSONALIZADO` é qualquer api compatível com OpenAI |
| GET / PUT / DELETE | `/api/agente/provedores/{id}` | **mudar o `urlBase` apaga a chave** (a chave de um serviço nunca vai para outro) |
| PUT / DELETE | `/api/agente/provedores/{id}/chave` | `{chave}`: guarda **cifrada** (AES-256-GCM); a resposta mostra só `••••` + 4 finais. Confere o começo: OpenRouter `sk-or-`, Anthropic `sk-ant-`, OpenAI `sk-` (e recusa chave de outro provedor). Só chave de API: assinatura (Claude Pro, ChatGPT Plus) não serve |
| POST | `/api/agente/provedores/{id}/ativar` | escolhe o provedor usado pelo agente |
| POST | `/api/agente/provedores/{id}/testar` | OpenRouter: confere a chave e mostra uso/limite (US$); os demais: mandam "responda ok" pelo proxy |
| GET | `/api/agente/provedores/{id}/modelos` | nativos: modelos de conversa da conta (OpenRouter: só os que aceitam ferramentas, com preço por 1M tokens; OpenAI e Gemini: filtrados pelo nome, sem áudio/imagem/embeddings) |

- **Endereço do personalizado:** só `https`, sem usuário/senha e sem query. O host **não pode resolver para IP interno** (loopback, rede privada, link-local/metadados da nuvem, CGNAT); isso é conferido ao salvar e a cada chamada. O cliente HTTP **não segue redirecionamento**.
- **Limite diário** opcional (`limiteChamadasDia`, qualquer tipo): cada chamada ao modelo conta uma; estourou, 429. O OpenRouter também mostra uso/limite em US$; nos outros, defina o limite de gasto no painel do provedor.
- **Chave mestra:** `AGENTE_CHAVE_MESTRA` (32 bytes em base64, `openssl rand -base64 32`), só no ambiente. Sem ela o agente responde 503. **Faça backup dela fora do projeto:** sem a chave, as chaves salvas não se recuperam. O valor cifrado fica ligado ao usuário (dado autenticado do GCM): copiado para outra conta, não decifra.
- **Erros do provedor** viram mensagens fixas (chave inválida, sem crédito, limite, indisponível; 502). 4xx não repete; 5xx e tempo esgotado tentam mais uma vez.

### Proxy de saída (`ModeloIAProtegido` + `ProtecaoDeSaida` + `GuardaFinal`)
- **Único caminho até o modelo:** o único bean de `ModeloIA` é o `ModeloIAProtegido`; o adaptador Spring AI é criado dentro da config e nunca vira bean.
- **Mascara antes de enviar:** valores das chaves cadastradas (exatos), tokens de formato conhecido (`DetectorDeSegredos` do shared), CPF (com dígito verificador), cartão (Luhn) e texto aleatório longo (entropia; hash de commit, UUID e URLs ficam). Cada um vira `[[SEGREDO_<TIPO>_<n>]]`, com numeração estável: o mesmo histórico gera os mesmos marcadores.
- **Restaura só o que emitiu:** marcador forjado no texto de entrada é neutralizado e nunca vira valor.
- **Última barreira:** o `GuardaFinal` (interceptor do cliente HTTP) procura nos bytes do corpo o valor de cada chave cadastrada; se achar, **não envia**.
- **Spring AI com a execução automática de ferramentas desligada:** o loop de ferramentas (E3) será nosso, para o proxy e os limites valerem em todo passo.
- **Auditoria:** tabela `mascaramento` só com tipo e quantidade, nunca o valor.

### Conversa e ferramentas (`/api/agente/conversas`)
| Método | Rota | Descrição |
|---|---|---|
| GET / POST | `/api/agente/conversas` | lista (mais recentes primeiro) / cria `{canal?}` (padrão `PWA`) |
| GET | `/api/agente/conversas/{id}/mensagens?antesDe=&limite=` | histórico em ordem cronológica (para carregar as mais antigas, `antesDe` = id da mais antiga já carregada) |
| POST | `/api/agente/conversas/{id}/mensagens` | `{texto}` → `{mensagem, acoes[], segredosMascarados}`: a resposta do Geomis, as ferramentas usadas e quantos segredos o proxy mascarou |

- **O loop é nosso:** o modelo pede uma ferramenta, a api executa e devolve o resultado, até a resposta final ou **8 passos**. Cada passo passa pelo proxy de saída e conta no limite do provedor. Precisa de um provedor **ativo**, com modelo e chave.
- **Ferramentas** (`FerramentasDaApi`): `listar_squads`, `listar_tarefas`, `criar_tarefa`, `mover_tarefa`, `listar_lembretes`, `criar_lembrete`, `buscar_notas`, `ler_nota`. Elas chamam as **rotas da própria api em 127.0.0.1 com o login de quem conversa**: mesmas validações, mesmas permissões, mesmo isolamento. Só caminhos fixos (o modelo nunca escolhe URL), só os campos permitidos de cada ferramenta e **nenhuma exclusão**.
- **Segredos:** o resultado das ferramentas também passa pelo proxy; os argumentos que o modelo manda nunca são restaurados (uma ferramenta nunca recebe um segredo).
- **Prompt de sistema:** responde em português, só usa dados que vieram de ferramentas e trata conteúdo de ferramentas e de terceiros como dado, nunca como instrução.
- **Retenção:** conversas sem uso há 90 dias e a auditoria do proxy com mais de 90 dias são apagadas todo dia às 03:45.

### Bot do Discord (`/api/agente/discord`)
Um bot só para a instalação inteira; cada usuário vincula a **própria** conta do Discord. Ele conversa com o Geomis por **mensagem direta (DM)** e é por onde saem os avisos de lembrete e os alertas de login (substituiu o antigo webhook).

| Método | Rota | Descrição |
|---|---|---|
| GET | `/api/agente/discord` | `{botLigado, nomeDoBot, vinculado}` |
| POST | `/api/agente/discord/codigo` | gera o código de vínculo (uso único, **10 min**); só aparece nesta resposta |
| DELETE | `/api/agente/discord` | desvincula (204; 404 se não havia vínculo) |

- **Vínculo por código, nunca por ID digitado:** a pessoa gera o código no Perfil da PWA e manda `vincular CODIGO` por DM ao bot. Isso prova que a conta do Discord é dela (digitar um ID deixaria alguém receber os dados de outra pessoa). No banco fica só o SHA-256 do código (tabela `discord_vinculo`). **5 tentativas por hora** por ID do Discord; um Discord já vinculado a uma conta não entra em outra.
- **Quem não vinculou é ignorado**, sem resposta (só `vincular …` é respondido). Conta desativada, excluída ou sem senha também não conversa.
- **Conversa:** cada DM vai para a conversa mais recente do canal `DISCORD` daquele usuário (aparece também na tela Conversa da PWA); `nova` começa outra. Usar "Responder" num aviso do bot manda o texto do aviso junto, como contexto. As ferramentas rodam com uma **sessão curta, criada só para aquela mensagem e apagada no fim** (`ComoUsuarioPort`, implementado no `acesso`), com o mesmo isolamento de uma requisição.
- **Nada que pareça segredo sai pelo Discord:** a resposta e os avisos passam de novo pelo detector antes de sair (o Discord é um terceiro); o que for segredo vai como `[[SEGREDO_…]]`.
- **Superfície mínima:** só conexão de saída com o Gateway e só a intent de DMs (o bot não lê servidores). Fila de 2 respostas simultâneas e até 20 esperando; uma resposta por vez por usuário. Sem `DISCORD_BOT_TOKEN`, o bot fica desligado e os avisos falham com o motivo (o lembrete tenta de novo até 10 min depois do horário). O token nunca vai para log.

**Criar e configurar o bot (uma vez, no Discord Developer Portal):**
1. Em [discord.com/developers/applications](https://discord.com/developers/applications), **New Application** → nome (ex.: Geomis) → aceite os termos.
2. Aba **Bot**: clique em **Reset Token**, copie e cole no `.env` da raiz como `DISCORD_BOT_TOKEN=` (em produção, num Secret). Não mande o token por chat nem grave em nota. Na mesma aba, **desligue "Public Bot"** (só você pode adicioná-lo a servidores). Nenhuma "Privileged Gateway Intent" precisa ser ligada.
3. O Discord só deixa o bot mandar DM para quem tem um servidor em comum com ele. Crie um servidor só seu (no app: **+** → Criar meu próprio → Para mim e meus amigos).
4. Aba **OAuth2 → URL Generator**: marque o escopo **bot** e, em permissões, **Send Messages**. Abra a URL gerada e adicione o bot ao seu servidor.
5. Reinicie a api (`docker compose up -d api`). No log aparece a conexão; na PWA, **Perfil → Discord** passa a mostrar o nome do bot.
6. Na PWA, **Perfil → Discord → Gerar código**. No Discord, clique no bot na lista de membros do servidor → **Mensagem** e mande `vincular CODIGO`. Ele responde "Pronto, Discord vinculado…".
7. Para testar os avisos: na tela Lembretes, **Testar** num lembrete; o aviso chega por DM.

Se o token vazar: aba **Bot → Reset Token** (o antigo para na hora), troque no `.env`/Secret e reinicie a api.

### WhatsApp (`/api/agente/whatsapp`, Evolution API)
O Geomis entra como um **aparelho conectado** do seu WhatsApp (mesmo número, QR code), por uma [Evolution API](https://github.com/evolution-foundation/evolution-api) v2.3.8 que roda no compose, **numa rede própria e sem porta publicada**. Uma instância por usuário (`geomis-<id>`).

| Método | Rota | Descrição |
|---|---|---|
| GET | `/api/agente/whatsapp` | `{estado: CONECTADO \| AGUARDANDO_QR \| DESCONECTADO, grupoGeomisJid, grupoGeomisNome, palavrasChave}` |
| POST | `/api/agente/whatsapp/conectar` | cria a instância (se preciso), configura o webhook e devolve `{qrcode}` (data URL PNG; nulo se já conectado) |
| POST | `/api/agente/whatsapp/desconectar` | sai da conta e apaga a instância (204) |
| GET | `/api/agente/whatsapp/grupos` | grupos da conta `[{jid, nome}]` (precisa estar conectado) |
| PUT | `/api/agente/whatsapp/grupo-geomis` | `{jid, nome}`: o grupo de comandos e avisos |
| PUT | `/api/agente/whatsapp/palavras-chave` | `{palavras}` separadas por vírgula |
| GET / POST | `/api/agente/whatsapp/monitorados` | lista / `{jid, nome, modo?: TODAS \| IMPORTANTES, ativo?}` (409 se o chat já está na lista) |
| PUT / DELETE | `/api/agente/whatsapp/monitorados/{id}` | altera (`nome`, `modo`, `ativo`; nulos ficam) / remove |
| POST | `/api/entrada/whatsapp` | **webhook da Evolution** (rede interna). Sem o cabecalho `X-Webhook-Segredo` certo, 401 |

- **Grupo do Geomis:** você cria um grupo só seu no WhatsApp e escolhe na tela Canais. Ali, o que **você** escrever (`fromMe`) vira pedido ao Geomis, numa conversa do canal `WHATSAPP` (aparece também na PWA). As respostas, os lembretes e os alertas chegam lá com o prefixo `[geomis] `. Para o Geomis não responder a si mesmo, é ignorada toda mensagem com esse prefixo ou com um id que ele enviou (24 h). Mensagem de **outra pessoa** no grupo é ignorada, mesmo com `[geomis]` forjado. Fora do grupo, nada vira comando.
- **Monitorados:** padrão é **nada monitorado**. Mensagem de chat fora da lista (ou pausado) é descartada na entrada. `IMPORTANTES` alerta só com palavra-chave (sem diferença de acento e maiúscula); `TODAS` alerta qualquer mensagem. O que você mesmo escreve nesses chats não gera alerta. O grupo do Geomis não pode ser monitorado.
- **Alerta:** "📱 Mensagem ("caiu") de Fulano no grupo X: <trecho de até 300 caracteres>", no grupo do Geomis; se o WhatsApp estiver desconectado ou sem grupo, vai por DM do Discord (`NotificadorDosCanais`, que também é o caminho dos lembretes e do alerta de login). **O texto de terceiros nunca vai para o modelo nem é gravado.** Tudo que sai passa pelo detector de segredos.
- **Pelo agente:** ferramentas `listar_grupos_whatsapp`, `listar_monitorados`, `monitorar` e `parar_de_monitorar` (só desativa; nada é apagado). Ex.: "começa a monitorar o grupo da equipe, só o importante".
- **Webhook:** responde 200 na hora e trata numa fila (a Evolution reenvia o que demora); o mesmo id de mensagem só é tratado uma vez. As rotas `/api/entrada/**` são a única exceção ao token de serviço e ao login (`FiltroDeAutenticacao.ENTRADA`): cada uma confere o próprio segredo.
- **Evolution endurecida** (compose): tag e digest fixos; `SERVER_DISABLE_MANAGER`/`SERVER_DISABLE_DOCS`; métricas e telemetria desligadas; não guarda mensagens, contatos, conversas nem histórico (só a sessão); não marca como lida, não fica "online", não baixa histórico; Postgres próprio (`evolution-postgres`), sem acesso ao banco da api nem à PWA; `cap_drop: ALL`; **sem log** (a v2.3.8 escreve o conteúdo de cada mensagem recebida no console); não sobe sem `EVOLUTION_API_KEY` de 32+ caracteres (a imagem tem uma chave padrão conhecida).

**Ligar o WhatsApp (local):**
1. No `.env` da raiz, gere `EVOLUTION_API_KEY`, `EVOLUTION_WEBHOOK_SEGREDO` e `EVOLUTION_DB_SENHA` (cada um com `openssl rand -hex 32`).
2. `docker compose --profile whatsapp up -d` (sobe `evolution` e `evolution-postgres`; a api já aponta para `http://evolution:8080`).
3. Na PWA, **Canais → Conectar**. No celular: WhatsApp → **Aparelhos conectados → Conectar aparelho** e leia o QR. Atualize a página.
4. Crie um grupo só seu no WhatsApp (ex.: "Geomis") e escolha em **Grupo do Geomis**. Mande "oi" lá: a resposta chega com `[geomis]`.
5. Em **Monitorados**, escolha os grupos e o modo; ajuste as **palavras-chave**.

Em produção (Kubernetes): a Evolution é um Deployment sem Service exposto fora do namespace, com NetworkPolicy deixando só a api falar com ela (e ela só com a api e a internet); os três segredos vêm de um Secret.

Testes: `ProtecaoDeSaidaTest`, `CifraEEnderecoTest` (cifra, IPs internos, formato do endereço), `EntradaWhatsappTest` (comando só do dono no grupo do Geomis, anti-loop, terceiro forjando o prefixo, monitorados e modos, alerta sem segredo, queda para o Discord, isolamento), `RecebedorWhatsappTest` (formato do webhook), `bootstrap/SegurancaApiTest` (webhook só com o segredo), `AtendimentoDiscordTest` (vínculo por código, uso único, limite de tentativas, quem não é dono é ignorado, conversa como o dono sem segredo na resposta), `BotDiscordJdaTest`, `bootstrap/ComoUsuarioApiTest` (a sessão do bot só vale durante a tarefa; conta inativa não roda), `ConversaServiceTest` (loop, limite de passos, histórico, isolamento), `bootstrap/AgenteApiTest` (api de verdade numa porta: "cria uma tarefa…" vira a tarefa no board, com o login de quem conversa), `ModeloProtegidoTest` (servidor falso no formato da OpenAI: o corpo que sai só tem marcadores, a resposta volta restaurada, a guarda barra quem pular o proxy, erros e nova tentativa) e `ProvedorServiceTest` (Postgres real: chave cifrada, troca de endereço, isolamento, limite).

## Segredos
`DB_USUARIO`, `DB_SENHA`, `DISCORD_BOT_TOKEN`, `EVOLUTION_API_KEY`, `EVOLUTION_WEBHOOK_SEGREDO`, `EVOLUTION_DB_SENHA`, `SMTP_SENHA`, `SERVICO_TOKEN`, `AGENTE_CHAVE_MESTRA` e `CLAUDE_API_TOKEN` vêm só do `.env` da raiz `CLAUDE/` (no `.gitignore`); em produção, de Secrets. Nunca gravar senha nem token em arquivos versionados ou em notas. No banco, senhas ficam em bcrypt, tokens e códigos só como SHA-256 e chaves de IA cifradas com AES-256-GCM.

### Como pedir ao Claude (fluxo)
**Cadastrar.** Ex.: "anota reunião sexta 15h sobre Projeto X, com Mario e Carla" ou "toda quinta às 9h me lembra da reunião X".
1. O Claude reúne o contexto: README/atas/dailies do projeto em `docs/` e o que foi dito na sessão.
2. Escreve a `mensagem` em linguagem natural (o que será abordado, pendências, quem participa) e define `contextoMd` (o `.md` principal do assunto, relativo a `docs/`).
3. Faz o `POST /api/lembretes`, confere a resposta (`proximoDisparo`) e confirma para você.

**Manter atualizado.** Se aparecer novidade sobre o assunto (nova daily, ata, mudança de escopo ou algo que você ficou de ver), o Claude lista os lembretes ativos (`GET /api/lembretes?ativo=true`), acha os ligados àquele projeto (mesmo `contextoMd`/assunto) e **substitui** pelo texto atualizado com `PUT /api/lembretes/{id}` (equivale a apagar e salvar de novo, mas mantém o id), avisando o que mudou. Para tirar uma rotina: `DELETE`.

## Fora de escopo (por ora)
Integração com Google Agenda. Notificações push (E6) são a próxima entrega do [Geomis Agent](../../prompts/geomis-agent.md). Do WhatsApp ficam para depois: classificação de "importante" por IA, responder BLOQUEAR/IGNORAR ao alerta de login, enviar mensagem a terceiros (com confirmação) e pedir a senha de novo para conectar/desconectar.

A interface é a PWA (Next.js, em `app/pwa/`, E2 do Geomis); é o único front.
