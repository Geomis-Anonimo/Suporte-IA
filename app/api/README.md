# api

API da base CLAUDE, organizada como **monolito modular**: cada domínio é um módulo Maven independente, e todos rodam juntos num único Spring Boot, num único container e num único banco **PostgreSQL**. Módulos de domínio: **lembretes**, **tarefas** (board estilo Azure, [seção abaixo](#módulo-tarefas)) e **docs** (notas de projeto, anexos e contatos, [seção abaixo](#módulo-docs)). No módulo **lembretes**, você pede ao Claude para anotar uma reunião ou rotina, a API registra e **avisa no Discord** no horário combinado, com um texto em linguagem natural, os participantes e o `.md` de contexto. Spring Boot 3.5, PostgreSQL + Flyway + Spring Data JPA, arquitetura hexagonal em cada módulo, roda em Docker (não precisa de Java instalado).

Decisões do refinamento original (quando ainda era só `lembretes-api`): [REFINAMENTO.md](REFINAMENTO.md).

## Módulos
```
app/api/
  pom.xml          # pai (packaging pom): lista os módulos e as versões
  shared/          # api-shared: o que todo módulo usa
                   #   core/      DadosInvalidosException, RecursoNaoEncontradoException
                   #   core/port/ RelogioPort (agora + fuso), NotificadorPort (enviar texto)
                   #   core/seguranca/ DetectorDeSegredos (tokens/chaves de formato conhecido; nunca devolve o valor)
                   #   infra/     DiscordWebhookNotificador, SharedConfig (beans de relógio, Discord e detector)
                   #   presentation/ApiExceptionHandler  -> erros viram {"erro": "..."} (400/404/502)
  lembretes/       # api-lembretes: domínio de lembretes (rotas /api/lembretes)
                   #   resources/db/migration/V202612031000__lembretes_inicial.sql -> lembrete, disparo
  tarefas/         # api-tarefas: board de tarefas (rotas /api/squads, /api/projetos, /api/tarefas)
                   #   resources/db/migration/V202612031010__tarefas_inicial.sql   -> squad, projeto, tarefa
  docs/            # api-docs: notas de projeto (rotas /api/docs, /api/anexos, /api/contatos)
                   #   resources/db/migration/V202612041000__docs_inicial.sql      -> documento, documento_versao, anexo, contato
  bootstrap/       # api-bootstrap: ApiApplication + application.properties; gera o api.jar
  migracao/        # script único SQLite -> Postgres (ver "Banco")
  data/api.db      # SQLite antigo, só como backup até a conferência (não versionado)
```
Regras dos módulos:
- **Um módulo de domínio depende só de `shared`, nunca de outro domínio.** O Maven garante isso: um módulo não enxerga as classes de outro sem declarar a dependência no `pom.xml`.
- **Cada módulo é dono das próprias tabelas.** As migrações Flyway ficam em `src/main/resources/db/migration/` do módulo e são aplicadas na subida (o Flyway acha as de todos os módulos no classpath). Detalhes em [Banco](#banco-postgresql).
- **Cada módulo tem o próprio `@Configuration`** em `infra/config/`. O `bootstrap` encontra todos pelo component scan a partir de `dev.api`.
- **Propriedades:** as comuns usam o prefixo `api.*` (`api.fuso`, `api.discord.webhook-url`) e as de cada módulo usam o nome dele (`lembretes.*`).

### Como criar um módulo novo (ex.: `tarefas`)
1. Crie a pasta `app/api/tarefas/` com um `pom.xml` (artifactId `api-tarefas`, pai `api-parent`, dependência de `api-shared`, como em `lembretes/pom.xml`).
2. Crie o código em `dev.api.tarefas.{core,infra,presentation}` e a primeira migração em `src/main/resources/db/migration/V<AAAAMMDDHHmm>__tarefas_inicial.sql`. A persistência segue o padrão `XEntity` (espelho da tabela, com `de()`/`paraDominio()`) + `XJpaRepository` (Spring Data) + `JpaXRepository` (implementa a porta do core).
3. Inclua `<module>tarefas</module>` e a versão de `api-tarefas` no `pom.xml` pai, e adicione a dependência no `bootstrap/pom.xml`.
4. No `Dockerfile`, inclua as linhas `COPY tarefas/pom.xml tarefas/` e `COPY tarefas/src tarefas/src`.

## Como subir
O `docker-compose.yml` fica na **raiz `CLAUDE/`** e é compartilhado: serviços novos entram nele como novos `services:`.
1. Na raiz `CLAUDE/`, copie `.env.example` para `.env` e preencha `DB_USUARIO`, `DB_SENHA` (longa e aleatória: `openssl rand -hex 32`) e `DISCORD_WEBHOOK_URL`.
2. Na raiz `CLAUDE/`, rode `docker compose up -d --build`. Sobe o `postgres` e, quando ele estiver saudável, a `api`.
3. A API fica em `http://127.0.0.1:8080` (só acessível na própria máquina). Logs: `docker logs -f api`.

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

### Migração dos dados do SQLite (uma vez só)
Leva o `data/api.db` para o Postgres mantendo os ids, numa transação só (se algo falhar, nada é gravado). Recusa rodar se o Postgres já tiver dados.
1. `docker compose up -d --build` e espere a api subir (o Flyway cria as tabelas).
2. Em `app/api/`: `bash migracao/migrar-sqlite-para-postgres.sh`.
3. Confira a tabela "sqlite × postgres" que ele mostra. Disparos de lembretes já apagados ficam de fora (o SQLite não tinha FK).

O `api.db` **não é apagado**: fica como backup até você conferir o board e os lembretes.

**Levar os dados para a produção:** suba a api lá uma vez (o Flyway cria as tabelas) e transfira **só os dados**, sem a tabela de histórico do Flyway:
```bash
docker exec postgres sh -c 'pg_dump -U "$POSTGRES_USER" --data-only --exclude-table=flyway_schema_history -Fc api' > dados-api.dump
pg_restore -h <host> -U <usuario> -d <banco> --data-only dados-api.dump    # no banco de produção, ainda vazio
```
Apague o `dados-api.dump` depois (contém os dados).

## Módulo lembretes

### Como o aviso funciona
- Job a cada 60 s procura lembretes cujo disparo (`ocorrência − antecedência`) está a até **1 min** de acontecer. Com antecedência padrão de 5 min, o aviso sai quando faltam 5–6 min ("Daqui 5 min…").
- Texto do aviso: cabeçalho "⏰ Daqui N min: **título**" + `mensagem` (linguagem natural, escrita pelo Claude no cadastro) + participantes + caminho do `.md` de contexto. Sem `mensagem`, usa a `descricao`.
- Discord fora do ar: o lembrete continua pendente e tenta de novo no minuto seguinte, até 10 min após o horário; depois é descartado (`EXPIRADO` na tabela `disparo`).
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
Erros: `400` (validação/data passada), `404`, `502` (Discord indisponível em `/testar`); corpo `{"erro": "..."}`.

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
A tela "Tarefas" da [interface-grafica](../interface-grafica/README.md) mostra o board com arrastar e soltar. O Claude cria e move tarefas por HTTP, conforme as regras no `CLAUDE.md` da raiz.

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

### Importação da antiga pasta `docs/` (uma vez só)
Roda a api com o perfil `importar-docs` (sem servidor web e sem o agendador de lembretes), com a pasta montada **somente leitura**:
```bash
# na raiz CLAUDE/, com a api e o postgres no ar (Git Bash: MSYS_NO_PATHCONV=1 e "$(pwd -W)")
MSYS_NO_PATHCONV=1 docker compose run --rm --no-deps -v "$(pwd -W)/docs:/importar:ro" api --spring.profiles.active=importar-docs
```
- `.md` vira nota (com a data do arquivo); arquivos em `anexos/` vão para a nota da mesma pasta com o mesmo prefixo de data, ou para o `README.md` do projeto; `contatos.json` vira contatos; `INDEX.md` é pulado.
- **Idempotente:** o que já existe é pulado. O log mostra o relatório (só caminhos e motivos): importados, pulados e recusados.
- **Em produção:** o mesmo, como um Job do Kubernetes com a pasta montada só leitura, ou levando os dados com `pg_dump --data-only` (seção "Banco").

Feita em 04/12/2026: 113 notas, 4 anexos e 20 contatos, 0 recusados. A exportação (`/api/docs/exportar`) devolveu os 117 arquivos **idênticos byte a byte** aos da pasta.

### Arquitetura do módulo
```
docs/src/main/java/dev/api/docs/
  core/domain/        Documento, Caminho (valida e deduz tipo/squad/projeto/data), VersaoDocumento, ResumoDocumento,
                      Anexo, TipoAnexo (extensão + assinatura do arquivo), Contato, TipoDocumento
  core/application/   DocumentoService (versão, histórico, lixeira, busca, árvore), AnexoService, ContatoService
    port/             DocumentoRepository, AnexoRepository, ContatoRepository
  infra/persistence/  Entity + JpaRepository + adaptador JPA (busca em SQL nativo parametrizado; edição com trava da linha)
  infra/importacao/   ImportadorDocs + ImportarDocsRunner (só no perfil importar-docs)
  infra/exportacao/   ExportadorZip
  infra/config/       DocsConfig
  presentation/       DocumentoController, AnexoController, ContatoController + dto/DocsDtos
```
Testes: `CaminhoTest`, `DocumentoTest` (domínio), `DocumentoServiceTest` e `ImportadorDocsTest` (Postgres real; inclui a volta importar → exportar com os mesmos bytes) e `bootstrap/DocsApiTest` (HTTP, cabeçalhos de segurança).

## Segredos
`DB_USUARIO`, `DB_SENHA` e `DISCORD_WEBHOOK_URL` vêm só do `.env` da raiz `CLAUDE/` (no `.gitignore`); em produção, de Secrets. Nunca gravar senha nem a URL do webhook em arquivos versionados ou em notas.

### Como pedir ao Claude (fluxo)
**Cadastrar.** Ex.: "anota reunião sexta 15h sobre Projeto X, com Mario e Carla" ou "toda quinta às 9h me lembra da reunião X".
1. O Claude reúne o contexto: README/atas/dailies do projeto em `docs/` e o que foi dito na sessão.
2. Escreve a `mensagem` em linguagem natural (o que será abordado, pendências, quem participa) e define `contextoMd` (o `.md` principal do assunto, relativo a `docs/`).
3. Faz o `POST /api/lembretes`, confere a resposta (`proximoDisparo`) e confirma para você.

**Manter atualizado.** Se aparecer novidade sobre o assunto (nova daily, ata, mudança de escopo ou algo que você ficou de ver), o Claude lista os lembretes ativos (`GET /api/lembretes?ativo=true`), acha os ligados àquele projeto (mesmo `contextoMd`/assunto) e **substitui** pelo texto atualizado com `PUT /api/lembretes/{id}` (equivale a apagar e salvar de novo, mas mantém o id), avisando o que mudou. Para tirar uma rotina: `DELETE`.

## Fora de escopo (por ora)
WhatsApp (envio pago/complexo), autenticação, integração com Google Agenda, redação por IA dentro da API.

A interface gráfica fica fora da API: é o app desktop [interface-grafica](../interface-grafica/README.md) (JavaFX), que consome estas rotas.
