# PROMPT: Notas de projeto no Postgres (E0c do Geomis Agent)

> Status: **backend implementado em 04/12/2026, antes da E0b** (a pedido do Messias, para centralizar tudo no banco e aposentar a pasta `docs/`). Importação feita: 113 notas, 4 anexos, 20 contatos; exportação conferida byte a byte. A tela Notas fica para a PWA (E2 do [Geomis](geomis-agent.md)).
>
> **Diferenças em relação ao texto abaixo** (decididas na implementação, para manter simples e os módulos independentes):
> - **Sem `usuario_id` ainda:** entra na E0b, junto com as outras tabelas.
> - **`squad` e `projeto` são os slugs em texto** (saem do caminho), não FKs para as tabelas do board: o módulo `docs` depende só de `shared`, como manda a regra dos módulos. Também não cria squad/projeto no board.
> - **Segredo na nota dá 400** (como os outros erros de validação da api), não 422.
> - **Paginação por `limite` + `pagina`** (máx. 100 por página), em vez de cursor: o volume é pequeno e o índice cobre a ordem.
> - **Lixeira sem limpeza automática:** nada é apagado de vez (decisão de 04/12: notas são permanentes).
> - O detector de segredos ficou no `shared` (`DetectorDeSegredos`), para o proxy de saída da E1 reaproveitar.

## 0. Decisões tomadas
- **Fonte única: Postgres.** As notas de `docs/` (atas, dailies, READMEs, fluxos, alinhamentos) passam a viver no banco. **Sem cópia em arquivo e sem sincronização** (decisão de 04/12).
- **NoSQL e SQLite descartados:** as notas são Markdown com poucos campos (time, projeto, data, tags), e o Postgres cobre isso com busca de texto em português e `jsonb`. Um banco a mais seria mais um serviço para proteger e fazer backup.
- **O conteúdo continua em Markdown**, e cada nota mantém o **caminho** de hoje (`guardian/projects/mercado-pago/reunioes/2026-11-20-x.md`). Assim, os links que já existem em `tarefa.link`, `projeto.contexto_md` e `lembrete.contexto_md` continuam válidos.
- **Princípios:** código simples de ler, sem overengineering e com o máximo de segurança.

## 1. Objetivo
- **Messias:** consultar, buscar e editar as notas com facilidade, pela tela "Notas" da PWA (E2 do Geomis).
- **Claude:** consultar, buscar e editar as notas pela API, com busca melhor que o `grep` de hoje (sem acento, por relevância, com filtros).
- **Geomis:** a ferramenta `buscar_docs` (E3) usa a mesma busca, no PC e no celular.
- **Persistência:** histórico de versões (nada se perde), lixeira e backup junto do resto do banco (`pg_dump`).

## 2. Módulo `docs` da api
Módulo novo, no mesmo padrão de `lembretes` e `tarefas` (core sem Spring/JPA, `infra/persistence` com JPA, migração Flyway própria).

### 2.1 Tabela `documento`
| Campo | Tipo | Regras |
|---|---|---|
| `id` | bigint identity | |
| `usuario_id` | bigint FK | dono; sempre da sessão |
| `caminho` | texto | ex.: `guardian/projects/mercado-pago/reunioes/2026-11-20-x.md`; único por usuário (ver §2.4) |
| `tipo` | texto | `DAILY`, `ATA`, `README`, `FLUXO`, `ALINHAMENTO`, `NOTA`; sai do caminho (§2.4) |
| `squad_id` | bigint FK, opcional | sai da 1ª pasta do caminho (ex.: `guardian`) |
| `projeto_id` | bigint FK, opcional | sai de `projects/<slug>/` |
| `titulo` | texto | o 1º `# título` do Markdown; se não houver, o nome do arquivo |
| `data` | date, opcional | sai do nome (`AAAA-MM-DD-…`) |
| `tags` | jsonb | lista de textos, como nas tarefas |
| `conteudo_md` | texto | Markdown; limite de 1 MB |
| `busca` | tsvector **gerado** | título (peso A) + tags (peso B) + conteúdo (peso C); ver §4 |
| `versao` | int | começa em 1; sobe a cada edição |
| `criado_em` / `atualizado_em` | timestamptz | |
| `excluido_em` | timestamptz, opcional | lixeira (§2.3) |

`squad_id` e `projeto_id` usam as tabelas do board: o squad e o projeto da nota são os mesmos das tarefas. Se a pasta ainda não existe no board, o squad/projeto é criado (como o `CLAUDE.md` já manda hoje para as tarefas).

### 2.2 Histórico (`documento_versao`)
- A cada `PUT`, a versão anterior (conteúdo, título, tags, versão, data) vai para `documento_versao` **na mesma transação**.
- Dá para listar, ver e **restaurar** uma versão (a restauração vira uma versão nova; nada é sobrescrito).
- Sem limite de versões nesta entrega. Notas são texto pequeno; revisar se passar de alguns milhares de linhas.

### 2.3 Lixeira
- `DELETE` só preenche `excluido_em`. A nota some das buscas e da árvore.
- Restaurar limpa o campo. **Nada é apagado de vez automaticamente:** as notas são dados permanentes do projeto (decisão de 04/12). A lixeira pode ser filtrada por data na tela.

### 2.4 Caminho: a estrutura de pastas de hoje, sem arquivos
- **Validação:** minúsculas, `a-z 0-9 - _ / .`, termina em `.md`, até 300 caracteres, **sem `..`, sem `/` no início e sem `//`**.
- **Metadados saem do caminho** (o Claude não precisa preencher à mão):

| Caminho | `tipo` | squad / projeto / data |
|---|---|---|
| `<time>/dailies/AAAA-MM-DD-daily.md` | `DAILY` | squad = `<time>`; data do nome |
| `<time>/projects/<p>/README.md` | `README` | squad, projeto |
| `<time>/projects/<p>/…/reunioes/AAAA-MM-DD-<assunto>.md` | `ATA` | squad, projeto, data |
| `<time>/projects/<p>/…/fluxo-<assunto>.md` | `FLUXO` | squad, projeto |
| `<time>/alinhamento/…` | `ALINHAMENTO` | squad, data se houver |
| qualquer outro (`infra/`, `processos/`, `dailies/README.md`…) | `NOTA` | squad, projeto se houver |

- **Subpastas dentro de um projeto** (ex.: `tela-web/projects/backoffice/retencao/reunioes/…`) continuam valendo: o projeto é `backoffice`, e o resto fica no caminho.
- **Mover/renomear** = `PUT` com outro `caminho`. A api recalcula tipo, squad, projeto e data e responde com os links (`tarefa.link`, `contexto_md`) que apontavam para o caminho antigo, para atualizar.

### 2.5 Anexos (`anexo`)
HTML, PDF, TXT e imagens que hoje ficam em `anexos/`.
- Campos: `id`, `documento_id` (FK), `nome`, `tipo_conteudo`, `tamanho`, `sha256`, `dados` (bytea), `criado_em`.
- **Limite: 15 MB por arquivo.** Só as extensões `pdf`, `html`, `txt`, `png`, `jpg`, `jpeg`, `json`, conferindo o tipo real pelos primeiros bytes.
- **Download sempre como anexo**, nunca aberto inline: `Content-Disposition: attachment`, `X-Content-Type-Options: nosniff` e `Content-Security-Policy: sandbox`. Um HTML recebido de terceiros não roda dentro da PWA.

### 2.6 Contatos
`docs/contatos.json` vira a tabela `contato` (`usuario_id`, `squad_id`, `nome`, `email`, `UNIQUE (usuario_id, lower(email))`), com CRUD em `/api/contatos`. É o que o Claude usa para convidar para reuniões.

## 3. Rotas (`/api/docs`)
| Método | Rota | Descrição |
|---|---|---|
| GET | `/api/docs?busca=&squadId=&projetoId=&tipo=&tag=&de=&ate=&limite=&cursor=` | lista **sem o conteúdo**: id, caminho, título, tipo, data, tags e um **trecho com o termo destacado**. Com `busca`, ordena por relevância; sem, por data desc. Padrão 20, máximo 100 |
| GET | `/api/docs/{id}` | a nota inteira (com `versao`) |
| GET | `/api/docs/por-caminho?caminho=…` | a nota pelo caminho (para seguir os links de tarefas e lembretes) |
| GET | `/api/docs/arvore?squadId=` | árvore time → projeto → notas (id, caminho, título, data). **Substitui o `INDEX.md` e as listas de reuniões dos READMEs** |
| POST | `/api/docs` | `{caminho, conteudoMd, tags?}` → 201. Caminho repetido: 409 |
| PUT | `/api/docs/{id}` | `{conteudoMd, tags?, caminho?, versao}` → 200. **Se `versao` não for a atual: 409** (alguém editou antes; recarregar) |
| DELETE | `/api/docs/{id}` | vai para a lixeira → 204 |
| POST | `/api/docs/{id}/restaurar` | tira da lixeira |
| GET | `/api/docs/{id}/versoes` / `/versoes/{v}` | histórico |
| POST | `/api/docs/{id}/versoes/{v}/restaurar` | cria uma versão nova com aquele conteúdo |
| POST / GET / DELETE | `/api/docs/{id}/anexos`, `/api/anexos/{id}` | upload (multipart), download, remover |
| GET | `/api/docs/exportar?squadId=` | `.zip` com os `.md` e anexos na estrutura de pastas, para backup ou leitura fora do app. É uma exportação; o original continua no banco |

- **Busca:** `websearch_to_tsquery('portugues_sem_acento', :busca)`: aceita texto livre, `"frase exata"` e `-excluir`, e **nunca quebra** com entrada estranha. Relevância com `ts_rank_cd`; trecho com `ts_headline` (só nos 20 da página, porque é caro).
- **Sem `docs/` em disco:** nenhuma rota lê ou grava arquivos.

## 4. Índices e busca (sem gargalo)
Regras gerais e a varredura das outras tabelas: [api-postgres.md §4.1](api-postgres.md).

- **Configuração de busca sem acento** (na migração):
  ```sql
  CREATE EXTENSION IF NOT EXISTS unaccent;
  CREATE TEXT SEARCH CONFIGURATION portugues_sem_acento (COPY = portuguese);
  ALTER TEXT SEARCH CONFIGURATION portugues_sem_acento
    ALTER MAPPING FOR hword, hword_part, word WITH unaccent, portuguese_stem;
  ```
  Com a configuração explícita, `to_tsvector` é imutável e pode ir numa **coluna gerada**: o índice fica sempre em dia, sem trigger.
  **Produção:** `unaccent` precisa ser criada pelo admin do banco (o usuário da api não é superusuário). A migração usa `IF NOT EXISTS` e o README explica o comando.
- **Coluna `busca`:**
  ```sql
  busca tsvector GENERATED ALWAYS AS (
    setweight(to_tsvector('portugues_sem_acento', coalesce(titulo, '')), 'A') ||
    setweight(to_tsvector('portugues_sem_acento', coalesce(tags::text, '')), 'B') ||
    setweight(to_tsvector('portugues_sem_acento', coalesce(conteudo_md, '')), 'C')
  ) STORED
  ```

| Índice | Consulta que atende |
|---|---|
| `GIN (busca) WHERE excluido_em IS NULL` | busca de texto (o principal) |
| `UNIQUE (usuario_id, caminho)` | abrir por caminho; impedir caminho repetido |
| `(usuario_id, squad_id, projeto_id, data DESC) WHERE excluido_em IS NULL` | árvore e lista do time/projeto, mais recentes primeiro |
| `(usuario_id, tipo, data DESC) WHERE excluido_em IS NULL` | "dailies do guardian desta semana", "atas de novembro" |
| `GIN (tags jsonb_path_ops) WHERE excluido_em IS NULL` | filtro por tag (`tags @> '["gmud"]'`) |
| `(projeto_id)` e `(squad_id)` | FKs (excluir projeto/squad) |
| `(usuario_id, excluido_em DESC) WHERE excluido_em IS NOT NULL` | tela da lixeira |
| `documento_versao`: `UNIQUE (documento_id, versao)` | histórico; cobre a FK |
| `anexo`: `(documento_id)` | anexos da nota; FK |

- **Paginação por cursor** (data + id, ou relevância + id), nunca `OFFSET` grande.
- **Conteúdo grande** (`conteudo_md`, `anexo.dados`) nunca entra em listagem: só em `GET /{id}` e no download.
- **Volume esperado:** hoje são ~120 arquivos; mesmo com 100 mil notas, a busca com GIN responde em milissegundos.
- **Fora desta entrega:** busca por significado (`pgvector` + embeddings, índice HNSW). A tabela já comporta uma coluna nova depois.

## 5. Segurança
- **Isolamento:** toda consulta filtra por `usuario_id` da sessão; nota de outro usuário dá 404.
- **Sem segredos nas notas** (regra do `CLAUDE.md`): ao salvar, os detectores de alta confiança do proxy de saída (§8.1 do Geomis: padrões de token, chave e URL de webhook) **recusam** o conteúdo com 422, dizendo o tipo e a linha, nunca o valor. Enquanto a E1 não existir, um detector simples de padrões é criado aqui e reaproveitado depois.
- **Markdown exibido sem HTML cru:** na tela da PWA, o Markdown é convertido com HTML desligado e o resultado é sanitizado. Links só `http`, `https` e `mailto`.
- **Validações:** caminho (§2.4), 1 MB de conteúdo, anexos (§2.5), campos desconhecidos dão 400.
- **Logs:** nunca registram conteúdo de nota, só id, caminho e tamanho.
- **Backup:** o `pg_dump` do README da api passa a cobrir as notas. A cópia de backup fica fora do repositório, como `docs/` hoje.

## 6. Migração do `docs/` atual (uma vez só)
- **Onde roda:** em **produção**, depois do deploy (decisão de 04/12). Localmente, só para testar o importador.
- **(Feito e removido em 04/12/2026; ficou no commit `9cccda1`.)** **Importador** na própria api, ativado só pelo perfil `importar-docs` (não existe rota HTTP para isso). Exemplo no compose local (em produção, o equivalente é um Job do Kubernetes com a pasta montada só leitura):
  ```
  docker compose run --rm -v ./docs:/importar:ro api --spring.profiles.active=importar-docs
  ```
- Lê a pasta montada **somente leitura**, para o usuário ADMIN inicial:
  - cada `.md` vira um `documento` (caminho relativo, metadados pela §2.4, `criado_em` = data do nome ou do arquivo);
  - cada arquivo em `anexos/` vira um `anexo` da nota `README.md` do projeto (ou da nota de mesmo prefixo de data, se houver);
  - `contatos.json` vira `contato`;
  - `INDEX.md` **não** é importado (vira a rota `/arvore`).
- **Idempotente:** caminho que já existe é pulado. Pode rodar de novo sem duplicar.
- **Relatório no fim:** quantos importados, pulados e recusados (ex.: segredo detectado, caminho inválido), com o caminho de cada recusado.
- A pasta `docs/` **não é apagada**: fica como backup até o Messias conferir. Depois ele decide se arquiva (zip) ou apaga.

## 7. Tela "Notas" (PWA)
- **Esquerda:** árvore time → projeto → notas (pela rota `/arvore`), com campo de busca. A busca mostra os resultados com o trecho destacado.
- **Centro:** a nota renderizada. Botão **Editar** troca para um editor Markdown (texto + pré-visualização). **Salvar** manda a `versao`; se der 409, avisa "esta nota mudou, recarregar?" sem perder o que foi digitado.
- **Direita (ocultável):** tags, data, links (tarefas e lembretes que apontam para a nota), anexos e histórico de versões com "restaurar".
- **Nova nota:** escolhe time e projeto e digita o nome; o caminho é montado no padrão (ex.: `reunioes/AAAA-MM-DD-<assunto>.md`).
- **Links das tarefas:** o link do card de tarefa na PWA abre a nota nesta tela.
- Atalhos no padrão das outras telas: `Ctrl+N`, `Ctrl+F`, `Ctrl+S` (salvar), `F5`, `Esc`.

## 8. O que muda no `CLAUDE.md` (na implementação)
- **Notas pela API, não por arquivo:** criar com `POST /api/docs`, ler com `GET`, editar com `PUT` mandando a `versao`; buscar com `GET /api/docs?busca=…` antes de criar (não duplicar).
- **Corpo JSON de arquivo UTF-8** (`--data-binary @arquivo.json`), como já é com as tarefas, por causa dos acentos no Windows.
- **Índices automáticos:** sai a regra "atualizar o índice e o `docs/INDEX.md`"; a árvore é a rota `/arvore`. Continua a regra de atualizar o "Estado atual" do README do projeto (é conteúdo, não índice).
- **Estrutura:** a seção "Estrutura" troca a árvore de `docs/` pela explicação dos caminhos (§2.4).
- **Contatos:** `/api/contatos` no lugar de `docs/contatos.json`.
- Continua fora: `init.json` (dados do usuário e glossário) segue como arquivo local nesta entrega.

## 9. Testes
- **Domínio:** validação de caminho (`..`, `/` inicial, maiúsculas, extensão); metadados de cada linha da tabela da §2.4, inclusive subpasta dentro de projeto.
- **Repositório (Testcontainers):**
  - busca sem acento: "reuniao" acha "Reunião"; "cancelamento" acha "cancelamentos" (radical);
  - título pesa mais que conteúdo na ordem;
  - `websearch_to_tsquery` com entrada estranha (`"`, `&`, `:*`) não dá erro;
  - nota na lixeira não aparece na busca;
  - os índices da §4 existem (`pg_indexes`).
- **Concorrência:** dois `PUT` com a mesma `versao`: o 2º recebe 409, e o histórico tem a versão do 1º.
- **Segurança:** nota de outro usuário dá 404; conteúdo com um token falso (`ghp_…`) dá 422 sem o valor na resposta nem no log; anexo HTML sai com `attachment` e `sandbox`; anexo com extensão trocada (exe renomeado) é recusado.
- **Importador:** uma pasta de exemplo com dailies, atas, README, anexo e `contatos.json`; rodar duas vezes não duplica; arquivo com segredo vai para os recusados.

## 10. Documentação
- `app/api/README.md`: módulo `docs` (rotas, busca, caminho), importador, comando da extensão `unaccent` em produção.
- `app/pwa/README.md`: tela Notas.
- `CLAUDE.md`: as mudanças da §8.
- `docs/INDEX.md` deixa de existir depois da conferência (a árvore é a rota).

## 11. Critérios de aceite
1. Rodo o importador e todas as notas de `docs/` aparecem na tela Notas, com time, projeto, tipo e data certos. O relatório bate com a quantidade de arquivos.
2. Busco "cancelamento mercado pago" (sem acento) e a ata certa vem primeiro, com o trecho destacado.
3. Edito uma nota na tela, salvo, e vejo a versão anterior no histórico; restauro e volta.
4. Claude cria uma ata pela API, e ela aparece na árvore do projeto sem atualizar índice nenhum à mão.
5. Edito a mesma nota no app e o Claude tenta salvar com a versão antiga: ele recebe 409 e minha edição não se perde.
6. Clico no link de uma tarefa e abre a nota certa na tela Notas.
7. Tento salvar uma nota com um token: é recusada, dizendo o tipo e a linha.
8. Excluo uma nota: some da busca, aparece na lixeira e posso restaurar.
9. "Exportar" gera um `.zip` com as pastas e os `.md` iguais à estrutura de hoje.
10. Todos os testes passam.
