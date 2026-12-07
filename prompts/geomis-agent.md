# PROMPT: Geomis Agent (api Java + PWA em Next.js)

> Status: **rascunho, aguardando validação** (atualizado em 04/12/2026). Nada foi implementado. A PWA é o único front.

## 0. Decisões já tomadas
- **Nome:** Geomis Agent. É um assistente pessoal inspirado no fluxo do Hermes Agent (escolher provedor → autenticar → escolher modelo → conversar por vários canais), mas **feito do zero** sobre a `app/api`. Copia-se o fluxo, não a marca, os textos nem o visual.
- **Provedor de IA inicial: OpenRouter.** Uma chave só dá acesso a modelos de vários fornecedores. Também entra um **provedor personalizado** (qualquer API compatível com o formato da OpenAI: endereço + chave + modelo, como o "custom endpoint" do Hermes), §4.1 (decisão de 04/12).
- **A chave é trocada pela tela, sem editar arquivo nem reiniciar container.**
- **WhatsApp via Evolution API** (self-hosted, Docker, modo Baileys/QR code), usando **o mesmo número pessoal** do Messias, como aparelho vinculado. Não haverá número nem chip novo.
- **Discord via bot** (não webhook), para dar para **responder** ao agente.
- **Segurança é a prioridade número 1** em todas as decisões (§8).
- **Código simples de ler, sem overengineering,** com o máximo de segurança. Na dúvida entre "elegante" e "óbvio", escolher o óbvio.
- **Banco: PostgreSQL + Flyway + JPA.** A migração da api inteira é a etapa **E0**, com spec própria em [api-postgres.md](api-postgres.md). Localmente roda como serviço no compose; em produção usa um banco novo no Postgres da VPS (Kubernetes), com usuário e senha próprios.
- **Login próprio** (§9.1): tabela de usuário com senha em **bcrypt** e **código de 6 dígitos por e-mail** como segundo fator.
- **Notificações push via Firebase Cloud Messaging (FCM),** que é gratuito, num módulo `notificacoes` (§9.2).
- **Produção:** VPS com Kubernetes, que o Messias já opera com segurança (um usuário e uma senha por banco, Secrets etc.).
  - O Ingress expõe **só o Next.js** (PWA + BFF, §9.4).
  - A api Java **não tem Ingress**: é acessível só dentro do cluster e só pelo BFF.
- **PWA em Next.js com BFF** (§9.4): o servidor do Next é o único que chama a api Java. Toda requisição leva o token do BFF + o token da sessão do usuário, e a api valida os dois.
- **Multiusuário:** cada usuário tem **um ecossistema só dele** (§9.3): tarefas, lembretes, conversas, credenciais e canais próprios, sem enxergar nada dos outros.
- **Tela Usuários** dentro da PWA, visível só para quem está logado como ADMIN.
- **Ataque de força bruta:** o alerta permite **bloquear só IPs**, nunca contas.
- **A PWA é o único front** (decisão de 04/12): todas as telas (login, Usuários, Conexão, Conversa, Canais, Tarefas, Lembretes, Notas) ficam nela, no celular e no computador. **O app desktop (`app/interface-grafica`) sai**: este repositório será refatorado, e nada novo é feito nele. Em produção a PWA fica em `https://geomis-ai.geomistechnologies.tech`, sempre com login (§9.1).
- **Proxy de saída local** (§8.1): segredos viram marcadores antes de ir ao modelo e só são restaurados em destinos locais. É determinístico, sem IA; um modelo local fica como camada 2 opcional.

## 1. Objetivo
Um agente pessoal que:
1. **conversa com o Messias** (PWA, Discord e, depois, WhatsApp) e **age** pelas ferramentas da própria api (tarefas, lembretes, busca nas notas);
2. **monitora o WhatsApp** e avisa quando chega algo importante;
3. **guarda as credenciais** (OpenRouter e bot do Discord) com segurança e deixa trocá-las pela tela.

Entregas, nesta ordem (cada uma funciona sozinha):

| # | Entrega | Resultado visível |
|---|---|---|
| E0 | Migrar a api para PostgreSQL + Flyway + JPA ([spec](api-postgres.md)) | Tudo funciona igual, já no Postgres. **Feita em 04/12** |
| E0b | Usuários e isolamento: módulo `acesso` (backend do login, §9.1) + `usuario_id` em tudo (§9.3) | Cada dado pertence a um usuário; o Messias vira o usuário ADMIN inicial e o que existe passa a ser dele. **Feita em 04/12** (backend; telas na E2) |
| E0c | Notas de projeto no Postgres, módulo `docs` ([spec](docs-no-banco.md)) | `docs/` vira tabela `documento`, com busca sem acento, histórico e fonte única. **Feita em 04/12, antes da E0b** (backend + importação) |
| E1 | Provedores de IA + proxy de saída (módulo `agente`) | A chave fica salva cifrada, é testada e os modelos são listados; nenhum segredo sai no conteúdo (§8.1). **Feita em 04/12** (backend; o "Entrar com OpenRouter" por OAuth PKCE e o provedor compartilhado do admin ficam para a E2, junto com as telas) |
| E2 | **PWA em Next.js + BFF** (§9, §9.1, §9.4): login, Usuários, Conexão, Conversa, Tarefas, Lembretes e Notas | Usar tudo pelo navegador ou instalado no celular, com login. **Feita em 05/12** (todas as telas; ficam para depois: streaming, OAuth PKCE do OpenRouter, provedor compartilhado do admin, arrastar cartões e "baixar meus dados") |
| E3 | Ferramentas do agente (tarefas, lembretes, `docs/`) | "Cria uma tarefa pra…" funciona na conversa. **Feita em 04/12** (backend: conversas, loop de até 8 passos, 8 ferramentas via rotas da api com o login de quem conversa; a tela Conversa e o streaming vêm na E2) |
| E4 | Canal **Discord** (bot) | Conversar e responder aos avisos pelo Discord. **Feita em 05/12** (código e testes; ligar depende do token do bot, ver README da api; os botões "Feito/Adiar/Abrir" ficam para depois) |
| E5 | Canal **WhatsApp** (Evolution) + tela Canais | Conectar por QR na PWA, monitorar mensagens e receber o alerta de "importante" no grupo do Geomis. **Feita em 05/12** (falta só ler o QR; pendências na §7.2) |
| E6 | **Notificações push** (FCM, §9.2) | Alertas e lembretes chegando como notificação no celular |

## 2. Contexto e restrições
- **Monolito modular Maven** (`app/api`), com novo módulo `agente`. Siga o "Como criar um módulo novo" do [app/api/README.md](../app/api/README.md).
  - `agente` depende **só de `shared`**.
  - Arquitetura hexagonal: `core/` sem Spring, `infra/` e `presentation/`.
  - Tabelas por migração Flyway em `agente/src/main/resources/db/migration/` ([api-postgres.md §4](api-postgres.md)).
  - `fail-on-unknown-properties=true` e erros sempre como `{"erro": "..."}`.
- **Muda um princípio atual:** o README da api diz "Sem IA e sem chave de API". Isso passa a valer só para `lembretes` e `tarefas`; o `agente` usa IA (§10).
- **Interface:** só a PWA em Next.js (`app/pwa/`, §9 e §9.4). O app JavaFX não recebe nenhuma tela nova.
- **Bibliotecas sugeridas** (confirmar versões na implementação):
  - conversa com o modelo: **Spring AI** (módulo OpenAI, com `base-url` = `https://openrouter.ai/api`, porque o OpenRouter é compatível com o formato da OpenAI). Regras para continuar seguro:
    - **execução automática de ferramentas desligada** (`internalToolExecutionEnabled(false)`): o Spring AI só devolve o pedido de ferramenta, e **o loop fica no nosso código**. Assim o proxy de saída (§8.1), a confirmação de envio e os limites de gasto e de iterações valem em todo passo;
    - **a chave nunca fica em `application.properties`:** é lida da tabela `credencial` (cifrada) a cada chamada, conforme o usuário;
    - o `RestClient.Builder` usado pelo Spring AI recebe o interceptor `GuardaFinal` (§8.1);
    - o Spring AI exige Spring Boot 3.4+ (hoje é 3.3.5): subir a versão do Boot junto da E0;
    - o que o Spring AI não cobre (lista de modelos, uso/limite da chave, OAuth PKCE) usa o `RestClient` do Spring direto;
  - Discord: **JDA**.
- **Fuso** `America/Sao_Paulo`; datas em ISO-8601 com offset.

## 3. Credenciais (E1)

### 3.1 Armazenamento
Tabela `credencial`:

| Campo | Tipo | Regras |
|---|---|---|
| `tipo` | texto (PK) | `DISCORD_BOT_TOKEN` (extensível). As chaves de IA ficam em `provedor_ia` (§4.1) |
| `valor_cifrado` | blob | AES-256-GCM com IV aleatório por gravação |
| `final` | texto | últimos 4 caracteres, só para exibição (`••••a1b2`) |
| `origem` | texto | `MANUAL` (colada) ou `OAUTH` (fluxo do OpenRouter) |
| `atualizadaEm` | instante | |
| `ultimoTesteEm` / `ultimoTesteOk` | instante / bool | resultado do último "Testar" |

- **Chave mestra:** `AGENTE_CHAVE_MESTRA` (32 bytes em base64) vem do `.env`, nunca do banco. Sem ela, o módulo sobe com o agente **desativado** e a tela mostra como gerar.
- **A api nunca devolve o valor:** nenhum GET retorna a chave, só `{tipo, configurada, final, origem, atualizadaEm, ultimoTeste…}`.
- **Logs:** nunca registram chave nem token. Haverá um teste garantindo isso (§11).
- **Trocar** substitui o valor; **remover** apaga a linha e desliga o que dependia dela (ex.: o bot do Discord para).

### 3.2 Rotas
| Método | Rota | Descrição |
|---|---|---|
| GET | `/api/agente/credenciais` | lista o estado de cada tipo (sem valores) |
| PUT | `/api/agente/credenciais/{tipo}` | `{valor}` → 204. Valida o formato antes (ex.: a chave do OpenRouter começa com `sk-or-`) |
| DELETE | `/api/agente/credenciais/{tipo}` | 204 |
| POST | `/api/agente/credenciais/{tipo}/testar` | testa contra o serviço real e devolve `{ok, detalhe}` (ex.: limite e uso da chave) |

## 4. Integração OpenRouter (E1)
- **Base:** `https://openrouter.ai/api/v1`, header `Authorization: Bearer <chave>`. A API é compatível com o formato de chat da OpenAI, com suporte a ferramentas (*tools*).
- **Porta no core:** `ModeloIA` (`responder(conversa, ferramentas, config) → resposta`), com o adaptador `OpenRouterModeloIA` em `infra/`. Outro provedor no futuro é só outro adaptador.
- **Endpoints usados** (confirmar caminhos na documentação do OpenRouter na implementação):
  - chat completions, para conversar;
  - lista de modelos, para o combo da tela (filtrar os que suportam *tools* e mostrar preço por milhão de tokens);
  - informações da chave (uso e limite), para o "Testar" e o indicador de gasto.
- **Headers opcionais de identificação do app** (`X-Title: Geomis Agent`): nada que identifique o usuário.
- **Configuração do agente** (tabela `agente_config`, editável na tela):
  - `provedor_ativo_id`: qual linha de `provedor_ia` (§4.1) está em uso; o `modelo` fica no próprio provedor, sem padrão fixo no código (§12);
  - `maxTokens`, `maxIteracoesFerramentas` (padrão 8) e `promptSistema` (texto base com quem é o Messias, regras e tom);
  - `limiteGastoDiarioUsd`: a api para de chamar o modelo ao atingir o limite e avisa.
- **Erros:** 401 (chave inválida) leva a tela de Conexão a mostrar "chave inválida". 402 (sem crédito) e 429 (limite) viram mensagens claras. Timeout ou 5xx: tenta uma vez de novo e depois devolve erro amigável.

### 4.1 Provedor personalizado (E1)
Para usar qualquer serviço compatível com o formato da OpenAI (ex.: API oficial da DeepSeek, revendedores, um servidor próprio). **Cada usuário cadastra quantos quiser**, numa tabela própria, e escolhe qual está ativo (decisão de 04/12).

Tabela `provedor_ia` (uma linha por provedor do usuário; o OpenRouter também é uma linha, com `tipo = OPENROUTER` e a URL fixa):

| Campo | Tipo | Regras |
|---|---|---|
| `id` | bigint | |
| `usuario_id` | bigint | dono; sempre da sessão (§9.3) |
| `tipo` | texto | `OPENROUTER`, `ANTHROPIC`, `OPENAI`, `GEMINI` ou `PERSONALIZADO` |
| `nome` | texto | só para exibir (ex.: "DeepSeek oficial"); único por usuário |
| `url_base` | texto | ex.: `https://api.exemplo.com/v1`; no `OPENROUTER` é fixa e não editável |
| `modelo` | texto | no personalizado é digitado; no OpenRouter vem da lista |
| `chave_cifrada` / `chave_final` | bytea / texto | AES-256-GCM, como a tabela `credencial` (§3.1); a api nunca devolve a chave |
| `limite_chamadas_dia` | int, opcional | controle de uso do personalizado (abaixo) |
| `compartilhado` | boolean | só do ADMIN: libera o provedor para os usuários com `usa_chave_do_admin` (§9.3) |
| `ultimo_teste_em` / `ultimo_teste_ok` | instante / boolean | resultado do "Testar" |
| `criado_em` / `atualizado_em` | instante | |

- **Ativo:** `agente_config.provedor_ativo_id` aponta para uma linha do próprio usuário (ou para uma compartilhada do admin, se ele usa a chave do admin). Trocar é só escolher na tela; a próxima mensagem já usa o novo.
- **A tabela `credencial`** fica para os outros segredos (bot do Discord etc.). As chaves de IA ficam só em `provedor_ia`, e o `ValoresConhecidos`/`GuardaFinal` (§8.1) também procuram por elas.
- **Rotas** (`/api/agente/provedores`): `GET` (lista, sem chave), `POST`, `PUT /{id}`, `DELETE /{id}`, `PUT /{id}/chave`, `POST /{id}/testar` e `POST /{id}/ativar`. Provedor de outro usuário: 404.
- **Mesmo caminho do OpenRouter:** o mesmo `ModeloIA` do Spring AI, só mudando `base-url`, chave e modelo. O proxy de saída (§8.1), o `GuardaFinal`, a confirmação de envio e o loop no nosso código valem igual.
- **O que não existe no personalizado:** lista de modelos, consulta de uso/limite da chave e "Entrar com…". O "Testar" manda uma mensagem curta ("responda ok") e mostra se funcionou.
- **Limite de uso:** como o preço não é conhecido, o controle é por **chamadas por dia**, contadas pela própria api (cada passo do loop de ferramentas conta uma). Ao chegar em 80% avisa; em 100% para e avisa, como o limite de gasto.
- **Segurança do endereço** (`url_base`), validada ao salvar e a cada chamada:
  - só `https://`; sem usuário/senha na URL;
  - o host **não pode resolver** para IP interno: loopback, rede privada (10/8, 172.16/12, 192.168/16), link-local (169.254/16, inclui metadados de nuvem), `::1`, `fc00::/7`. Impede apontar o "provedor" para serviços da sua rede ou do cluster;
  - **sem seguir redirecionamentos**;
  - mudar a `url_base` **apaga a chave** salva, para a chave de um serviço nunca ser enviada a outro sem querer.
- **Aviso de privacidade na tela**, ao escolher Personalizado: "Tudo o que você conversa (tarefas, notas, mensagens de WhatsApp) vai para esse serviço. Use só provedores com política clara de retenção e de não treinar com seus dados."
- **Usuários com a chave do admin** (§9.3): escolhem só entre os provedores do admin marcados como `compartilhado`, sem nunca ver a chave; o admin define o limite de gasto (OpenRouter) ou de chamadas por dia (personalizado) de cada usuário.

## 5. Autenticação na tela (E2: tela "Conexão" da PWA)
Fluxo inspirado no setup do Hermes: **provedor → autenticar → modelo → testar**.

```
┌ Geomis Agent ─────────────────────────────────────────────────────────┐
│ [Conexão] [Conversa] [Canais]                                         │
│                                                                       │
│ 1. Provedor     (•) OpenRouter     ( ) Personalizado (OpenAI compat.) │
│                                                                       │
│ 2. Autenticação                                                       │
│    Status: ● Conectado  chave ••••a1b2 (colada em 03/12 10:42)        │
│    [Entrar com OpenRouter]   ou   [Colar chave…]   [Testar] [Remover] │
│    Uso: US$ 0,42 de US$ 5,00 (limite da chave)                        │
│                                                                       │
│ 3. Modelo       [ buscar modelo…              ▾]  só com ferramentas ☑│
│                 entrada US$ x / saída US$ y por 1M tokens             │
│                                                                       │
│ 4. Limites      Gasto diário máx. [US$ 1,00]   Iterações [8]          │
│                                                  [Salvar]             │
└───────────────────────────────────────────────────────────────────────┘
```

- **"Colar chave…"** abre um diálogo com campo de senha (mascarado, com botão de olho, `autocomplete="off"`), valida o formato e faz o `PUT` seguido do "Testar". O campo é limpo ao fechar, e a chave nunca volta para o navegador.
- **"Entrar com OpenRouter"** usa o fluxo **OAuth PKCE** do OpenRouter, que gera uma chave sem copiar e colar:
  - a api gera o `code_verifier` e um `state` aleatório, guardados **só na api** (memória, 3 min, ligados à sessão);
  - a PWA abre a página de autorização do OpenRouter com `code_challenge` (S256) e `callback_url` = `https://geomis-ai.geomistechnologies.tech/conexao/openrouter/retorno` (local: o endereço de teste da PWA);
  - o Next recebe o `code` e o `state` e só os repassa à api, que confere o `state`, troca `code` + `code_verifier` pela chave e grava com `origem=OAUTH`;
  - **confirmar na documentação do OpenRouter** o formato aceito do `callback_url`. Se não der, essa opção fica fora da E2.
- **Lista de provedores:** a etapa 1 mostra os provedores cadastrados (nome, tipo, status do teste) com [+ Novo], [Editar], [Remover] e [Usar este]. O ativo fica marcado.
- **Personalizado:** a etapa 2 mostra os campos Nome, URL base e [Colar chave…]; a etapa 3 vira um campo de texto para o modelo; a etapa 4 troca o gasto em US$ por "Chamadas por dia". Aparece o aviso de privacidade da §4.1.
- **Indicadores:** "Conectado", "Chave inválida", "Sem crédito", "Não configurado" e "Chave mestra ausente".
- **Recomendação na tela** (texto de ajuda): criar no painel do OpenRouter uma chave **só para o Geomis**, com **limite de crédito**, e desativar nas configurações de privacidade os provedores que treinam com os dados.

## 6. Conversa e núcleo do agente (E2/E3)

### 6.1 Tela "Conversa" (PWA)
**É a tela inicial da PWA** depois do login: o chat com o Geomis.
- **Lista de conversas** (lateral no computador, gaveta no celular): título automático, data, busca e "Nova conversa". As conversas do Discord e do WhatsApp aparecem também, marcadas pelo canal.
- **Chat:** histórico com rolagem (carrega as mais antigas ao subir), campo de texto (no computador Enter envia e Shift+Enter quebra linha; no celular, botão Enviar) e indicador "pensando…".
- **Resposta aparecendo aos poucos** (streaming via SSE pelo Next), com o restaurador da §8.1 segurando marcadores incompletos.
- **Markdown** nas respostas (listas, código, tabelas), renderizado com HTML desligado e sanitizado.
- Cada resposta mostra, recolhidas, **as ferramentas que o agente usou** (ex.: "criou tarefa #42", com link para a tarefa).
- **Confirmação de envio a terceiros** (§8, item 4) aparece como cartão com destinatário, texto e os botões **Enviar** / **Cancelar**.
- Aviso "🛡 N segredos mascarados" quando o proxy agir (§8.1).
- Rodapé com o provedor e o modelo em uso, o custo ou as chamadas do dia, e um atalho para trocar de provedor.
- **Parar:** botão para interromper uma resposta longa.

### 6.2 Núcleo
- **Rota:** `POST /api/agente/conversas/{id}/mensagens` `{texto}` → resposta do agente com as ações executadas. `POST /api/agente/conversas` cria uma conversa (`canal`: `PWA`, `DISCORD` ou `WHATSAPP`).
- **Histórico:** tabelas `conversa` e `mensagem` (papel, texto, ferramentas chamadas, tokens, custo), com o histórico enviado ao modelo cortado por um limite de tokens.
- **Loop:** modelo → chamadas de ferramenta → resultados → modelo, até a resposta final ou até `maxIteracoesFerramentas`.

### 6.3 Ferramentas (E3)
As ferramentas **chamam as rotas REST da própria api via HTTP local**, o que reaproveita as validações e mantém a regra de módulos (§12):

| Ferramenta | Rota | Confirmação? |
|---|---|---|
| `listar_tarefas`, `criar_tarefa`, `mover_tarefa` | `/api/tarefas…` | não |
| `listar_lembretes`, `criar_lembrete`, `atualizar_lembrete` | `/api/lembretes…` | não |
| `buscar_docs` | `GET /api/docs?busca=…` e `GET /api/docs/{id}` (E0c), só leitura | não |
| `enviar_whatsapp` (para terceiros) | Evolution | **sim, sempre** (§8) |
| `excluir_*` | — | fora de escopo nesta versão |

## 7. Canais

### 7.1 Discord (E4)
> **Implementado em 05/12/2026.** Diferenças em relação ao texto abaixo, decididas na implementação (mais simples e mais seguras):
> - **Token no `.env`/Secret** (`DISCORD_BOT_TOKEN`), não na tabela `credencial` nem pela tela: o bot é um só para a instalação, como os outros segredos de infra; trocar exige reiniciar a api. A tabela `credencial` não foi criada.
> - **Só DMs**, sem canal de servidor (`discordCanalId`) e **sem a intent "Message Content"** (o conteúdo de DMs chega sem ela): o bot não lê servidores.
> - **Vínculo por código** (gerado no Perfil da PWA, uso único, 10 min, enviado ao bot como `vincular CODIGO`) em vez de digitar o ID: prova que a conta do Discord é da pessoa. Tabela `discord_vinculo`; vale para todos os usuários (§9.3), não só o dono.
> - **Ferramentas** rodam com uma sessão curta criada para a mensagem e apagada no fim (`ComoUsuarioPort` no `shared`, implementado no `acesso`).
> - **Avisos** por DM para o dono do lembrete; o alerta de tentativas de login vai para todos os admins ativos. A tela de vínculo ficou no **Perfil** (a tela "Canais" nasce com o WhatsApp, na E5).
> - **Pendente:** botões "Feito", "Adiar 1h" e "Abrir" nos avisos ("Responder" a um aviso já leva o texto dele como contexto).
- **Bot com JDA**, conectado ao Gateway (conexão de saída, sem porta aberta) e com a intent "Message Content" ligada.
- **Credencial** `DISCORD_BOT_TOKEN`, cadastrada pela tela "Canais", e **ID do usuário dono** em `agente_config.discordDonoId`.
- **Só responde ao dono.** Aceita DMs do dono e um canal configurado (`discordCanalId`). Mensagens de qualquer outra pessoa são ignoradas e registradas como tentativa.
- **Resposta a um aviso:** quando o Messias usa "Responder" numa mensagem do bot, a referência da mensagem dá o contexto (ex.: o lembrete de origem).
- **Botões nos avisos:** "Feito", "Adiar 1h" e "Abrir".
- **O bot substitui o webhook** (decisão de 03/12):
  - os avisos dos lembretes passam a sair pelo bot, na DM de cada usuário que vinculou o Discord;
  - o `DiscordWebhookNotificador` e a variável `DISCORD_WEBHOOK_URL` são removidos (código, `.env.example`, README e `CLAUDE.md`);
  - o passo a passo de criação e configuração do bot no Discord Developer Portal será ensinado ao Messias na hora de implementar a E4, e registrado no README.
- **Multiusuário (§9.3):** o bot é um só. Ele atende a quem vinculou o próprio ID do Discord no perfil e direciona cada mensagem ao ecossistema daquele usuário.

### 7.2 WhatsApp (E5)
> **Implementado em 05/12/2026** (código, testes e teste real contra a Evolution v2.3.8 até o QR code; ler o QR depende do Messias). Conferido no código da própria imagem (a documentação oficial tem formatos desatualizados). Diferenças em relação ao texto abaixo:
> - **Versão:** `evoapicloud/evolution-api:v2.3.8` com digest fixo (a CVE-2026-91997 afeta até a 2.3.7). Variáveis reais: `DATABASE_SAVE_DATA_*` (só `INSTANCE=true`), `SERVER_DISABLE_MANAGER`, `PROMETHEUS_METRICS=false`, `TELEMETRY_ENABLED=false`. A Evolution exige Postgres: tem um **próprio** (`evolution-postgres`), numa rede `whatsapp` separada. **Sem log** no container: a v2.3.8 escreve o texto de cada mensagem recebida no console.
> - **Webhook em `POST /api/entrada/whatsapp`** (não `/api/agente/canais/...`): `/api/entrada/**` é o prefixo genérico de webhooks internos, isento do token de serviço e do login, e cada rota confere o próprio segredo. O segredo vai no cabeçalho `X-Webhook-Segredo` (campo `headers` do `/webhook/set`).
> - **Configuração** em `whatsapp_config` (grupo do Geomis e palavras-chave por usuário), não em `agente_config`. Ids das mensagens enviadas ficam **em memória** por 24 h (o prefixo `[geomis]` cobre depois de reiniciar).
> - **Alerta não é gravado** (nem remetente/trecho): vai direto ao grupo do Geomis ou, sem ele, à DM do Discord.
> - `parar_de_monitorar` só desativa (regra "sem exclusões"); há também `listar_grupos_whatsapp`.
> - **Pendente:** classificação por IA, `enviar_whatsapp` a terceiros com confirmação, resposta BLOQUEAR/IGNORAR ao alerta de login, senha de novo para conectar/desconectar, Evolution no health check.
- **Serviço `evolution` no `docker-compose.yml`:**
  - imagem oficial com **tag fixa** numa versão corrigida (a CVE-2026-91997 afeta até a 2.3.7; confirmar a versão corrigida);
  - **sem `ports:` publicados**: só a rede interna do compose. A `api` fala com ela por `http://evolution:<porta>`;
  - métricas desligadas;
  - persistência mínima: não salvar mensagens, contatos nem histórico (variáveis `DATABASE_SAVE_DATA_*`; confirmar os nomes na doc v2).
- **Segredos no `.env`:** `EVOLUTION_API_KEY` (chave global, gerada longa) e `EVOLUTION_WEBHOOK_SEGREDO` (validado pela `api` no webhook).
- **Configuração da instância:** `readMessages=false` (não marca como lida), `alwaysOnline=false` e `syncFullHistory=false` (confirmar os nomes na doc v2).
  - Os grupos **não** são ignorados na instância. Quem decide o que é lido é a tabela de monitorados (abaixo), e o resto é descartado na entrada.
- **Conexão pela tela:** a tela "Canais" pede o QR code via `GET /api/agente/whatsapp/qrcode` (a api repassa da Evolution) e mostra o status (conectado, desconectado, aguardando QR) e o botão "Desconectar".
- **Recebimento:** webhook da Evolution (`MESSAGES_UPSERT`) para `POST /api/agente/canais/whatsapp/webhook`, só pela rede interna e com o segredo no header.
- **Só monitora o que o Messias pediu:** tabela `whatsapp_monitorado`, com `id`, `usuario_id`, `jid` (id do grupo ou contato no WhatsApp), `nome`, `tipo` (`GRUPO` | `CONTATO`), `modo` (`TODAS` | `IMPORTANTES`), `ativo` e `criado_em`.
  - **Padrão: nada é monitorado.** Mensagem de grupo ou contato fora da tabela (ou com `ativo=false`) é **descartada na entrada**: nem é processada nem vai ao modelo.
  - **CRUD padrão** em `/api/agente/whatsapp/monitorados` (listar, criar, editar, ativar/desativar, excluir), na tela Canais e na PWA.
  - **Pelo próprio agente**, com as ferramentas `listar_monitorados`, `monitorar` e `parar_de_monitorar` ("para de monitorar o grupo da família"). São ações internas, sem confirmação; o agente responde dizendo o que mudou.
  - **Escolher o grupo:** a tela lista os grupos da conta (via Evolution) para o Messias escolher, sem precisar digitar o `jid`.
- **Filtro de "importante"** (só para os monitorados no modo `IMPORTANTES`; no modo `TODAS`, toda mensagem gera alerta):
  1. **regras** (grátis): palavras-chave (ex.: "urgente", "produção", "caiu", "gmud"), editáveis na tela "Canais";
  2. **classificação por IA** (opcional, desligada por padrão): o modelo só **classifica**, sem ferramentas e com o texto tratado como dado.
- **Alerta:** vai para o **grupo do Geomis** (abaixo), com o Discord como alternativa. Exemplo: "[geomis] 📱 Mensagem importante de Fulano no grupo X: <trecho curto>". O alerta guarda só o remetente, o trecho e a regra que bateu; **a conversa não é guardada**.

**Grupo do Geomis (comandos e respostas pelo WhatsApp)**
- **O grupo:** o Messias cria no WhatsApp um grupo só para conversar com o Geomis e o escolhe na tela Canais. O `jid` fica em `agente_config.whatsappGrupoGeomis`.
- **Como separar quem fala:** é o **mesmo número**, então tanto as mensagens do Messias quanto as do Geomis chegam como "enviadas por mim" (`fromMe`). A separação é assim:
  - **Mensagem do Geomis:** toda mensagem que o Geomis envia começa com **`[geomis] `**. Além disso, a api guarda o **id de cada mensagem que enviou** (devolvido pela Evolution, guardado por 24 h).
    - Uma mensagem que chega com um desses ids **ou** começa com `[geomis]` é ignorada.
    - Isso evita o Geomis responder a si mesmo em loop.
  - **Mensagem do Messias:** é qualquer outra mensagem nesse grupo com `fromMe=true`, e vira um **comando** para o agente.
  - **Qualquer outra pessoa no grupo:** se alguém mais for adicionado, as mensagens dele são **ignoradas** (só `fromMe` vale como comando).
  - **Fora do grupo do Geomis,** nada vira comando. Os outros chats só passam pelo monitoramento.
- **Prefixo forjado:** como só mensagens `fromMe` contam, ninguém de fora consegue se passar pelo Geomis nem pelo Messias escrevendo `[geomis]`.
- **Lembretes e alertas da escada de login** também chegam nesse grupo. Exemplo: "[geomis] Ei, não se esqueça de fazer XX às 15h, ok?".

## 8. Segurança (obrigatório em todas as entregas)
1. **Superfície mínima:**
   - só o Next é exposto (Ingress em produção); a api fica só dentro do cluster (local: `127.0.0.1`);
   - a Evolution não publica porta;
   - o bot do Discord usa só conexão de saída;
   - o retorno do OAuth passa pelo Next, que só repassa `code` e `state` à api.
2. **Segredos:**
   - as credenciais ficam cifradas no Postgres, com a chave mestra fora do banco (`.env` local, Secret em produção);
   - os segredos de infra (`AGENTE_CHAVE_MESTRA`, `EVOLUTION_API_KEY`, `EVOLUTION_WEBHOOK_SEGREDO`, `SERVICO_TOKEN`, `SMTP_SENHA`, `DB_SENHA`) ficam só no `.env` / Secret, e o `.env.example` traz só os nomes;
   - nenhum segredo aparece em log, nota, tarefa, resposta de API ou mensagem do agente.
3. **Prompt injection:**
   - mensagens de terceiros (WhatsApp) entram sempre como **dados**, delimitadas e marcadas como não confiáveis, nunca como instrução;
   - o agente só recebe ordens do dono (ID do Discord, mensagens `fromMe` no grupo do Geomis no WhatsApp ou a PWA com sessão);
   - a classificação de "importante" roda sem ferramentas.
4. **Ações para fora exigem confirmação:** enviar WhatsApp a terceiros só depois de um "ok" explícito do Messias no mesmo canal, mostrando destinatário e texto.
5. **Ferramentas mínimas:**
   - sem shell, sem rede livre e sem escrita em arquivos;
   - notas só leitura (o `buscar_docs` usa o `GET /api/docs` da E0c);
   - sem exclusões nesta versão.
6. **Custo e abuso:** limite de gasto diário, limite de iterações por mensagem e limite de crédito na própria chave do OpenRouter.
7. **Rotas sensíveis:** toda rota exige token de serviço + sessão (§9.4). Ações críticas (trocar ou ver status de chave, conectar/desconectar WhatsApp, exportar dados, excluir conta) **pedem a senha de novo** se o último login tiver mais de 10 minutos.
8. **Privacidade no OpenRouter:** desativar no painel os provedores que treinam com os dados e preferir os de retenção zero.
9. **Dependências:** imagens com tag fixa (nada de `latest`); verificar as security advisories da Evolution antes de cada atualização.
10. **Proxy de saída:** todo conteúdo enviado ao modelo passa pelo sanitizador local da §8.1. Nenhum valor de credencial sai da máquina, exceto a chave do provedor ativo (OpenRouter ou personalizado) no header `Authorization`, porque é a autenticação com ele.

## 8.1 Proxy de saída (sanitizador local) — entra na E1
Objetivo: **nenhum segredo sai da rede dentro do conteúdo** enviado ao modelo. É uma camada local, **determinística e sem IA**: troca segredos por marcadores antes do envio e restaura depois, conforme o destino.

### Onde fica (não pode ser contornado)
```
AgenteService → ModeloIA (porta)
  → ModeloIAProtegido   decorator; é o ÚNICO bean ModeloIA: sanitiza tudo o que vai, restaura o que volta
    → OpenRouterModeloIA  construtor package-private; só a config o instancia, sempre embrulhado
      → GuardaFinal       ClientHttpRequestInterceptor no RestClient do Spring AI: procura nos BYTES do corpo
                          o valor exato de cada credencial cadastrada; se achar, BLOQUEIA (falha fechado) e alerta
```
O que é sanitizado: prompt de sistema, histórico, mensagens de terceiros e **resultados de ferramentas** (ex.: trechos de `docs/`).

### Detecção (`Detector`, plugável)
`interface Detector { List<Ocorrencia> detectar(String texto); }`, com `Ocorrencia(inicio, fim, tipo)`.

| Detector | Regra | Contra falso positivo |
|---|---|---|
| `ValoresConhecidos` | match exato dos valores das credenciais cadastradas (decifrados só em memória) | é exato |
| `Padroes` | `sk-or-…`, `sk-…`, `ghp_…`, `AKIA…`, JWT, `Bearer …`, URL de webhook do Discord, `senha=`/`password:`/`token=` | tamanho mínimo |
| `Cpf` | 11 dígitos, com ou sem máscara | dígito verificador |
| `Cartao` | 13 a 19 dígitos | Luhn |
| `Entropia` | palavra com 24+ caracteres e entropia de Shannon > ~4 bits/caractere | lista de exceções configurável (hash de commit, UUID) |

- **Configuráveis na tela:** e-mail e telefone (padrão: não mascarar) e a lista de exceções.
- **Sobreposição:** vence o trecho mais longo; em empate, a maior prioridade (`ValoresConhecidos` primeiro).

### Marcadores
- **Formato:** `[[SEGREDO_<TIPO>_<n>]]` (ex.: `[[SEGREDO_GITHUB_TOKEN_1]]`). O mesmo valor recebe sempre o mesmo marcador.
- **Numeração** pela ordem em que o valor aparece no histórico. Como o histórico só cresce, cada requisição re-sanitiza tudo e gera os mesmos números:
  - o mapa marcador↔valor vive **só em memória, durante a requisição**, e nunca vai para o banco;
  - o prefixo enviado fica estável, o que permite cache de prompt.
- **Anti-falsificação:** texto de entrada que já contenha algo no formato `[[SEGREDO_…]]` é neutralizado (escapado) antes do envio. O restaurador só aceita marcadores emitidos por ele mesmo naquela requisição.

### Restauração por destino
| Destino | Restaura? |
|---|---|
| PWA, com sessão autenticada (§9.1) | **sim** |
| Discord, mesmo sendo o dono (passa pelos servidores do Discord) | **não**: mostra o marcador |
| Envio para terceiros (WhatsApp) | **nunca**: um texto com marcador **bloqueia o envio**, e o agente avisa |
| Argumento de ferramenta | só em parâmetros marcados `aceitaSegredo` no schema da ferramenta, depois de parsear o JSON (nunca regex no JSON cru) |

- **Streaming:** o restaurador segura o texto enquanto houver um `[[` sem fechamento.

### Auditoria e logs
- **Tabela `mascaramento`:** `conversaId`, `tipo`, `quantidade` e `quando`, **sem valores**. A tela Conversa mostra "🛡 N segredos mascarados".
- **Logs** só com a versão sanitizada. Um conversor do Logback ainda mascara qualquer valor conhecido, como última defesa.

### Camada 2 (opcional, fora da E1)
Um modelo local (Ollama) para achar segredos em texto livre ("a senha é banana123"). Ele **soma** às regras, nunca as substitui, e só roda localmente.

### Limite conhecido
Nenhum filtro pega 100% de texto livre. O sanitizador soma às outras defesas da §8 (terceiros como dados, ferramentas mínimas e confirmação de envio), sem substituí-las.

## 9. Telas da PWA (resumo)
Um menu lateral (no celular, menu inferior), com as telas:

| Tela | O que faz | Entrega |
|---|---|---|
| **Login** / primeiro acesso / recuperar senha | §9.1 | E2 |
| **Conversa** (tela inicial) | §6.1 | E2 |
| **Tarefas** | board squad → projeto → tarefa, arrastar entre colunas (como o desktop de hoje) | E2 |
| **Lembretes** | listar, buscar, criar, editar, excluir, "Testar envio" | E2 |
| **Notas** | [docs-no-banco.md §7](docs-no-banco.md) | E2 |
| **Conexão** | provedores de IA (§5) | E2 |
| **Canais** | Discord (vincular ID, status) e WhatsApp (QR, status, grupo do Geomis, monitorados com CRUD, palavras-chave) | E4/E5 |
| **Perfil** | trocar senha, aparelhos confiáveis, sessões, baixar meus dados, excluir conta | E2 |
| **Usuários** (só ADMIN) | §9.1 | E2 |

- **Responsiva:** a mesma tela serve no celular e no computador (o board de tarefas vira lista por coluna no celular).
- **O comportamento das telas Tarefas e Lembretes** segue o que o app desktop faz hoje (README da `interface-grafica`), que serve só como referência até a refatoração.

## 9.1 PWA (E2)
App web, instalável no celular ("Adicionar à tela inicial") e usável no navegador do computador. É o único front do Geomis.

**Acesso local, só para testes (opcional): pela Cloudflare.**
- **Cloudflare Tunnel** (`cloudflared`): conexão de **saída** do PC para a Cloudflare, sem abrir porta no roteador.
  - Ele aponta **só para o Next** (serviço `pwa`, `127.0.0.1:3000`), **nunca para a api**.
- **Regra da Cloudflare (Access/Zero Trust):** só os e-mails liberados chegam até a PWA. O login do Geomis vem **depois**, como segunda barreira.
- **IP do cliente:** atrás da Cloudflare, o IP real vem no header `CF-Connecting-IP`. O Next só confia nele quando a requisição vem do túnel e o repassa como `X-Ip-Cliente`.
- **Ciente:** a Cloudflare termina o HTTPS na borda, então o tráfego da PWA passa decifrado por ela (incluindo os valores restaurados pelo proxy de saída, §8.1). Isso é aceito, já que é a regra escolhida para o acesso local.

**Requisitos:**
- **HTTPS obrigatório:** a PWA não instala nem roda service worker sem HTTPS.
- **Login** (detalhado abaixo), em qualquer ambiente.
- **Service worker:** guarda só os arquivos estáticos (o "casco" do app). **Nunca** guarda respostas da api, conversas ou segredos.
- **Notificações push:** ver §9.2.

### Login (usuário, senha e código por e-mail)
Fica num módulo `acesso` (depende só de `shared`) e usa **Spring Security** (bcrypt, filtros, `@PreAuthorize`), sem reinventar hash nem autorização.

**A regra é toda da api Java** (senha, código, escada e sessões). O Next só mostra as telas e guarda o cookie.

**Tabelas** (migrações Flyway):
- **`usuario`:** `id`, `nome`, `email` (único), `senha_hash` (**bcrypt, custo 12**; nulo até o primeiro acesso), `papel` (`ADMIN` | `USUARIO`), `ativo`, `criado_em`, `excluido_em` (exclusão lógica, §9.5).
- **`escada_tentativas`:** `chave` (`conta:<id>` ou `ip:<ip>`), `erros_seguidos`, `espera_ate`, `alerta_enviado_em`. É uma linha por conta e uma por IP.
- **`ip_bloqueado`:** `ip`, `motivo`, `bloqueado_em`, `bloqueado_por`. Removido pelo admin para liberar.
- **`codigo_verificacao`:** `id`, `usuario_id`, `codigo_hash` (SHA-256 do código; o código em texto nunca é gravado), `expira_em`, `tentativas`, `usado_em`, `criado_em`.

**Fluxo:**
1. A pessoa informa e-mail e senha, e a senha é conferida com bcrypt.
2. Se estiver certa, a api gera um código de **6 dígitos** com `SecureRandom` e envia por e-mail.
3. A pessoa digita o código e só então a sessão é criada.

**Quando o código é pedido (decisão de 04/12):**
- **Em todo login num aparelho novo.** Depois do código, a pessoa pode marcar "confiar neste aparelho": por **30 dias** o login nesse aparelho pede só a senha.
- **Aparelho confiável:** cookie `__Host-geomis_aparelho` (HttpOnly, Secure, SameSite=Strict) com um token aleatório de 32 bytes; a api guarda só o SHA-256 na tabela `aparelho_confiavel` (`usuario_id`, `token_hash`, `nome` tirado do user agent, `criado_em`, `expira_em`, `ultimo_uso_em`).
- **A senha é sempre pedida**, e a escada de espera vale igual em aparelho confiável.
- **Perde a confiança:** depois de 30 dias, ao trocar a senha (todos os aparelhos), ao "Esquecer este aparelho" no perfil ou quando o admin encerra as sessões da conta.

**Regras do código:**
- vale **10 minutos** e é de **uso único**;
- aceita no máximo **5 tentativas**; depois disso o código morre;
- gerar um código novo invalida o anterior;
- reenvio limitado a 1 por minuto e 5 por hora;
- a comparação é em tempo constante (`MessageDigest.isEqual`).

**Regras da senha e do login:**
- **Mensagens genéricas** ("e-mail ou senha inválidos"), para não revelar se o e-mail existe. A resposta tem o mesmo tempo quando o e-mail não existe (roda o bcrypt mesmo assim).
- **Senha mínima** de 12 caracteres.

**Escada de espera (contra força bruta):**

| Erros seguidos | Espera antes de poder tentar de novo |
|---|---|
| 5 | 5 minutos |
| 10 | 30 minutos |
| 15 | 2 horas + **alerta no WhatsApp** |
| 20 | 24 horas |
| 25 ou mais | 1 semana |

- **O que conta como erro:** senha errada e código de 6 dígitos errado contam na mesma escada.
- **Conta e IP separados:** os erros contam **por conta e por IP** (`escada_tentativas`). Vale a espera que for maior entre as duas.
- **Durante a espera:**
  - a tentativa é **recusada sem conferir a senha**;
  - ela **não sobe a escada** (senão um script chegaria em "1 semana" sem testar senha nenhuma);
  - a resposta é a mesma mensagem genérica de sempre.
- **Mensagem sempre genérica:** "Não foi possível entrar. Verifique os dados e tente novamente mais tarde." Nunca aparece "aguarde 30 minutos", "conta bloqueada" ou "e-mail não existe".
- **Zerar o contador:** um login completo (senha + código) zera a escada da conta e do IP. O admin também pode zerar pela tela Usuários.
- **IP real do cliente:** o Next lê o IP que o Ingress informou e repassa à api no header `X-Ip-Cliente`. A api **só aceita esse header em requisição com token do BFF válido**; em qualquer outro caso, ele é ignorado. Assim ninguém forja o IP para escapar da escada.

**Alerta e confirmação de ataque (a partir de 15 erros):**
1. **Aviso:** a api manda para o **grupo do Geomis no WhatsApp do Messias** (§7.2) (canal E5; até lá, Discord e push):
   > ⚠️ Geomis: 15 tentativas erradas seguidas de login na conta *Fulano*, a partir do IP 1.2.3.4 (e outros 2). Pode ser um ataque. Responda **BLOQUEAR** ou **IGNORAR**.
2. **A resposta só vale** se vier do próprio Messias (`fromMe`) no grupo do Geomis e em até 24 h. Respostas de qualquer outro chat são ignoradas.
3. **O que cada resposta faz:**
   - **BLOQUEAR:** os IPs das tentativas vão para `ip_bloqueado`, e todo login vindo deles é recusado (com a mesma mensagem genérica) até o admin liberar.
     - **Só IPs são bloqueados, nunca a conta,** para um atacante não conseguir trancar o dono para fora.
   - **IGNORAR:** a escada segue normalmente.
4. Cada alerta e cada decisão ficam no `acesso_log`.
- **Sessão:**
  - **criada pela api Java:** depois de senha + código, a api gera um token **opaco** e aleatório (32 bytes, `SecureRandom`; **não é JWT**);
  - **guardado só como hash:** a tabela `sessao` tem `token_hash` (SHA-256), `usuario_id`, `criada_em`, `ultimo_uso_em`, `expira_em`, `ip` e `user_agent`;
  - **expira** após **30 min** de inatividade no navegador comum, e após **7 dias** de inatividade na **PWA instalada** em aparelho confiável (decisão de 04/12). O Next informa no login se é a PWA instalada (`display-mode: standalone`); sem aparelho confiável, vale sempre 30 min;
  - **"Sair"** apaga a sessão na api;
  - o admin pode encerrar as sessões de uma conta;
  - um login novo sempre gera um token novo (proteção contra fixação de sessão).
- **Cookie (gravado pelo Next):** `__Host-geomis_sessao`, com `HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/` e sem `Domain`. Ele guarda só o token opaco.

**Cadastro e recuperação:**
- **Sem "cadastre-se" na tela de login.** Usuários só são criados por um admin.
- **Primeiro usuário (ADMIN):** criado na primeira subida a partir de `ACESSO_EMAIL_INICIAL` e `ACESSO_NOME_INICIAL`, só se a tabela estiver vazia. Ele define a senha pelo fluxo de primeiro acesso (abaixo), então **nenhuma senha passa pelo `.env`**.
- **Primeiro acesso / recuperar senha:**
  1. a pessoa informa o e-mail e recebe um código de 6 dígitos;
  2. com o código, ela define a senha;
  3. valem as mesmas regras do código e da escada;
  4. a resposta é sempre "se o e-mail existir, enviamos um código".

### Tela "Usuários" (só para ADMIN)
Fica **dentro da PWA** e só aparece no menu para quem está logado como ADMIN.
- **Lista:** nome, e-mail, papel, ativo, último acesso e situação na escada.
- **Novo usuário:**
  - o admin informa nome, e-mail e papel;
  - o sistema manda um e-mail de boas-vindas com o código de primeiro acesso;
  - **o admin nunca define nem vê a senha de ninguém.**
- **Ações:**
  - editar nome e papel;
  - ativar/desativar;
  - **zerar a escada**;
  - encerrar as sessões;
  - ver o `acesso_log` da conta.
- **Aba "IPs bloqueados":** lista com motivo e data, e o botão "Liberar".
- **Travas:**
  - o admin não pode se desativar nem se rebaixar;
  - o sistema nunca fica sem pelo menos um ADMIN ativo.
- **Autorização na api:** as rotas `/api/pwa/admin/**` exigem papel `ADMIN` (`@PreAuthorize`), e toda ação de admin vai para o `acesso_log`.

**Envio de e-mail:**
- `spring-boot-starter-mail` com SMTP do **Gmail com senha de app** (decisão de 04/12): `smtp.gmail.com`, porta 587 com STARTTLS obrigatório.
- `SMTP_HOST`, `SMTP_USUARIO` e `SMTP_SENHA` (a senha de app de 16 letras, **nunca** a senha da conta Google) ficam só no `.env` / Secret. A conta Google precisa ter verificação em duas etapas para gerar a senha de app; o passo a passo vai no README.
- Limite do Gmail (~500 e-mails/dia) é folgado para poucos usuários.
- O e-mail traz só o código e a validade. **Nunca** link com token, nem dados da conversa.

**Auditoria:** tabela `acesso_log` com evento (login ok, senha errada, código errado, bloqueio, saída), `quando` e IP. **Nunca grava senha nem código.**

## 9.3 Multiusuário: um ecossistema por usuário (E0b)
Cada usuário tem **os próprios** squads, projetos, tarefas, lembretes, conversas, credenciais (chave do OpenRouter), regras de "importante" e canais. Ninguém enxerga nada de outro usuário, nem o ADMIN: ele administra **contas**, não lê os dados delas.

> **Implementado em 04/12/2026** (backend; as telas vêm na E2). Diferenças em relação ao texto desta seção e da §9.1, decididas na implementação:
> - **O filtro por usuário fica nos adaptadores de persistência**, não nos serviços: cada adaptador recebe o `UsuarioAtualPort` (do `shared`) e filtra toda consulta. É um lugar só, impossível de esquecer num serviço novo, e o core não mudou. Sem usuário autenticado, o adaptador falha. O agendador de lembretes (sistema) tem dois métodos globais, explícitos.
> - **Sem FK de `usuario_id` para `usuario`:** os módulos não dependem do `acesso`; o isolamento é garantido pela api e coberto por testes de isolamento em cada módulo e por HTTP.
> - **"Pedir a senha de novo" nas ações críticas** virou: trocar senha, criar token pessoal e excluir conta exigem **sessão de login e a senha atual** no corpo (mais simples e mais forte que a janela de 10 minutos).
> - **Alerta de 15 erros** sai pelo notificador atual (Discord) até a E5 (grupo do Geomis no WhatsApp); a resposta BLOQUEAR/IGNORAR vem com a E5. Até lá, o bloqueio de IP é pela rota `POST /api/admin/ips-bloqueados`.
> - **Token pessoal** (`pat_...`, até 90 dias) para o Claude Code, criado pelo script `app/api/scripts/criar-token.sh`.

**Como (simples e explícito):**
- **Coluna `usuario_id bigint not null`** (com índice) em todas as tabelas "raiz" de cada módulo:
  - `squad`, `lembrete`, `conversa`, `credencial`, `agente_config`, `dispositivo` etc.;
  - as tabelas filhas herdam pelo pai (ex.: `tarefa` → `squad`).
  - Sem chave estrangeira entre módulos, para que um módulo de domínio continue dependendo só de `shared`.
- **Quem é o usuário:** o `usuario_id` **sempre vem da sessão**, nunca do corpo da requisição nem da URL.
  - Um `UsuarioAtual` no `shared` (lido do Spring Security) é passado aos serviços.
  - Todo repositório filtra por ele (`findByIdAndUsuarioId`…).
- **Recurso de outro usuário responde 404**, não 403, para não revelar que o recurso existe.
- **Dados que já existem:** uma migração Flyway cria o usuário ADMIN inicial (o Messias) e atribui a ele tudo o que já existe.
- **Sem acesso sem sessão, em nenhum ambiente** (decisão de 04/12: a PWA é o único front). Toda requisição precisa do token de serviço + sessão, senão recebe 401; não existe "modo dono" nem `LOCAL_TOKEN`. Localmente, testa-se fazendo login na PWA; os testes automáticos criam a própria sessão.
- **Por usuário:**
  - **OpenRouter: o admin decide ao criar o usuário** (e pode mudar depois na tela Usuários), com o campo `usa_chave_do_admin` (padrão `false`):
    - **`true`:** o usuário usa a chave do admin **sem nunca vê-la**, escolhendo entre os provedores do admin marcados como `compartilhado` (§4.1). O admin define um **limite de gasto obrigatório** para ele (diário e mensal). O uso é registrado por usuário, e o admin vê quanto cada um gastou;
    - **`false`:** o usuário cadastra a **própria chave** na tela Conexão. Sem chave, o agente fica desativado para ele, com o aviso "configure sua chave";
    - **se o admin trocar ou remover a chave dele,** isso vale na hora para todos que a usam;
  - **Modelo:** cada usuário escolhe o seu na tela Conexão. Um usuário que usa a chave do admin só pode escolher modelos da **lista permitida pelo admin**, para não estourar o custo com um modelo caro;
  - **WhatsApp:** uma instância da Evolution para cada usuário, e cada um lê o próprio QR;
  - **Discord:** um bot só (o do Geomis). Cada usuário vincula o **próprio ID do Discord** no perfil, e o bot direciona a mensagem para o ecossistema de quem escreveu. IDs não vinculados são ignorados.
- **Notas (E0c):** cada usuário tem as próprias, na tabela `documento` com `usuario_id`; o `buscar_docs` busca só nas notas de quem está conversando.
- **Testes de isolamento obrigatórios:** para cada rota, o usuário B tentando ler, alterar, mover ou excluir algo do usuário A recebe **404**, e nada muda no banco.

## 9.4 PWA em Next.js com BFF (E2)
```
Navegador ──HTTPS──> Ingress ──> Next.js (telas + BFF) ──rede interna──> api Java (sem Ingress)
            cookie __Host-geomis_sessao        headers: X-Servico-Token, Authorization: Bearer <sessão>, X-Ip-Cliente
```

**Projeto:**
- Fica em `app/pwa/`: Next.js (App Router) + TypeScript, com versão fixa no `package.json` e `package-lock.json` versionado.
- **Docker:**
  - imagem `node` com tag fixa, build `output: "standalone"`, roda como **usuário não-root**;
  - novo serviço `pwa` no compose local, em `127.0.0.1:3000`.
- **PWA:**
  - `app/manifest.ts` (recurso nativo do Next);
  - um service worker simples e próprio (cache só dos estáticos e recebimento do push do FCM), **sem plugin de PWA**.

**BFF, o único caminho até a api Java:**
- **Um módulo só:** `lib/api.ts`, com `import "server-only"` (o build falha se alguém tentar usá-lo no navegador). Toda chamada à api passa por ele, que adiciona os headers.
- **Nomes neutros:** nomes de arquivo, variável, header e rota **não revelam tecnologia nem arquitetura** (nada de "java", "bff", "spring", "postgres" em nomes).
  - Pelo mesmo motivo, os headers que entregam a tecnologia ficam desligados: `poweredByHeader: false` no Next, sem header `Server` nem páginas de erro padrão na api.
- **Telas** chamam o BFF por **Server Actions** ou **Route Handlers** do próprio Next. O navegador nunca conhece a URL nem os tokens da api Java.
- **Validação da entrada** com `zod` no BFF. A api Java valida de novo, porque nunca confia no BFF para regra de negócio.
- **Variáveis só do servidor** (nunca com prefixo `NEXT_PUBLIC_`): `API_URL` e `SERVICO_TOKEN`. No compose vêm do `.env`; no Kubernetes, de um Secret.
- **Erros da api** viram mensagens genéricas para o usuário. Detalhes ficam só no log do servidor.

**Na api Java, validar a requisição pelos headers:**
1. **`X-Servico-Token`:** comparado em tempo constante com o `SERVICO_TOKEN` (segredo longo e aleatório). Sem ele, ou errado: **401**. Isso prova que a requisição veio do BFF.
2. **`Authorization: Bearer <token da sessão>`:** o hash é buscado na tabela `sessao` (ativa e não expirada). Dele sai o `usuario_id`, porque **o usuário nunca vem de header próprio**. As únicas rotas sem sessão são as de login, código e primeiro acesso.
3. **`X-Ip-Cliente`:** só é considerado depois do passo 1 (usado na escada e no `acesso_log`).
4. **Filtro do Spring Security sem estado** (`SessionCreationPolicy.STATELESS`): a api não cria sessão nem cookie próprio.
5. **CSRF:** fica a cargo do Next, porque a api não usa cookie (ver abaixo).

**Rede no Kubernetes:**
- Service `ClusterIP` para a api Java, **sem Ingress**.
- **NetworkPolicy:** a api só aceita conexões do pod do Next (e do que for interno e necessário, como a Evolution chamando o webhook).

**Segurança no Next:**
- **CSRF:** cookie `SameSite=Strict`, mais a checagem de origem que as Server Actions já fazem. Nos Route Handlers que alteram dados, conferir o header `Origin`.
- **Headers de segurança** (no `next.config` ou `middleware`):
  - CSP restrita com nonce;
  - HSTS;
  - `frame-ancestors 'none'`;
  - `Referrer-Policy: no-referrer`;
  - `Permissions-Policy` mínima;
  - `X-Content-Type-Options: nosniff`.
- **`middleware.ts`:** sem o cookie de sessão, redireciona para o login. A validação **de verdade** é sempre a da api Java.
- **Dependências:** `npm audit` no build, com o mínimo de bibliotecas (Next, React, zod, Firebase web SDK).

**Login neste desenho:**
1. A tela envia e-mail e senha para a Server Action, e o BFF chama `POST /api/pwa/acesso/login`.
2. A api responde só "código enviado", junto com um `desafioId` temporário (5 min, uso único).
3. A tela envia o código + `desafioId`, e o BFF chama `POST /api/pwa/acesso/codigo`.
4. A api devolve o token da sessão, e o BFF grava o cookie `__Host-geomis_sessao`.

**O que o BFF expõe:** só as rotas que as telas usam (conversa, tarefas e lembretes do próprio usuário, perfil, usuários para o admin), não a api inteira.

## 9.5 Produção, monitoramento e dados (decisões de 04/12)

### Onde ficam os dados
- **Local (compose) é só para testes.** O Postgres do compose serve para desenvolver e rodar os testes; nada local é "de verdade".
- **Produção é a fonte única** depois do deploy (feito pelo Messias, na VPS/Kubernetes, com o Postgres que já existe lá). A api só recebe `DB_URL`, `DB_USUARIO` e `DB_SENHA` por variável de ambiente.
- **Notas:** o importador da E0c roda **em produção**, depois do deploy, com o `docs/` atual na estrutura que já existe.
- **Endereço da PWA:** `https://geomis-ai.geomistechnologies.tech` (só produção). Vai em `NEXT_PUBLIC_*`/config do Next e na origem permitida do CSRF/CORS; nunca fixo no código.

### Backup (responsabilidade do Messias no deploy)
Recomendado: `pg_dump` diário cifrado, 30 dias de retenção, uma cópia fora da VPS e um teste de restauração por mês. A `AGENTE_CHAVE_MESTRA` precisa de **backup separado**: sem ela, as chaves cifradas no banco não se recuperam.

### Health check e alerta
- **Cada serviço tem health check** usado pelo Kubernetes (liveness/readiness):
  - api: `/actuator/health` (só `UP`/`DOWN`, sem detalhes para fora; detalhes só na porta de gerência, dentro do cluster);
  - Next: `/api/saude`, que também confere se a api responde;
  - Postgres, Evolution e o bot do Discord entram no health da api como componentes.
- **Alerta quando algo cai:** uma rotina na api confere a cada 5 min Postgres, Evolution (instância conectada), bot do Discord, SMTP e o último disparo do agendador de lembretes.
  - Se um componente cai, avisa **pelo canal que ainda estiver de pé**, nesta ordem: grupo do Geomis no WhatsApp → DM do Discord → e-mail. Avisa uma vez ao cair e uma vez ao voltar (sem repetir a cada 5 min).
  - **Se a própria api ou o Next caírem**, ninguém de dentro avisa. Para isso, um monitor externo gratuito (ex.: UptimeRobot) chama `https://geomis-ai.geomistechnologies.tech/api/saude` e alerta por e-mail/app. A rota responde só `200` ou `503`, sem revelar nada.

### Limite de requisições (além da escada do login)
Duas camadas, sem biblioteca nova:
- **Ingress (por IP):** anotações do ingress-nginx (`limit-rps`, `limit-connections`), ex.: 10 req/s por IP. Corta abuso antes de chegar ao Next.
- **Next (por sessão), no `middleware.ts`:**

| Rota | Limite |
|---|---|
| geral | 120 requisições/min |
| conversa com o agente | 20 mensagens/min (custo de IA) |
| upload de anexo | 10/min |
| login, código e recuperação | a escada da api + 10/min por IP |

- Contadores em memória (janela deslizante simples). **Vale com 1 réplica do Next;** se um dia tiver mais, o limite por IP do Ingress continua valendo e o do Next passa a ser por réplica (aceitável).
- Estourou: `429` com mensagem genérica e `Retry-After`.

### Retenção
| Dado | Quanto tempo |
|---|---|
| **Notas de projeto, anexos, tarefas, lembretes** | **para sempre** (exclusão é lógica, §LGPD abaixo) |
| conversas com o agente (`conversa`, `mensagem`) | 90 dias sem uso, depois apagadas |
| mensagens de terceiros do WhatsApp | **o texto não é gravado**; só o alerta gerado (resumo, grupo/contato, horário) |
| auditoria do proxy (`mascaramento`) | 90 dias |
| `acesso_log` (logins, bloqueios) | 1 ano (investigação de ataque) |
| sessões, códigos, aparelhos confiáveis expirados | apagados pela limpeza diária |

### LGPD: exportar e excluir
- **Exportar:** no perfil, "Baixar meus dados" gera um `.zip` com JSON (tarefas, lembretes, provedores **sem chaves**, contatos) e as notas em `.md` com anexos. Exige senha + código na hora.
- **Excluir conta = exclusão lógica:** `usuario.excluido_em` é preenchido; sessões e aparelhos confiáveis são encerrados; login, bot e WhatsApp do usuário param; os dados **continuam guardados** e somem de todas as telas. O admin pode reativar.
- **Notas e demais dados:** a exclusão também é sempre lógica (`excluido_em`); nada é apagado de vez automaticamente.
- Atenção: a LGPD permite guardar após o pedido de exclusão quando há base legal (ex.: obrigação legal, exercício de direitos); vale registrar o motivo na política do sistema.

## 9.2 Notificações push (módulo `notificacoes`)
- **Firebase Cloud Messaging (FCM),** gratuito, usando o SDK Admin do Firebase em Java.
- **Credencial:** o JSON da service account do Firebase é montado como arquivo (local: caminho no `.env`; produção: Secret do Kubernetes). **Nunca entra no git nem no banco.**
  - A configuração *web* do Firebase (o `apiKey` que fica no JavaScript da PWA) é pública por natureza, não é segredo.
- **Tabela `dispositivo`:** `id`, `usuario_id`, `token_fcm`, `criado_em`, `ultimo_uso_em`.
  - O token é registrado depois do login e removido ao sair.
  - Quando o FCM disser que um token não é mais válido, ele é apagado.
- **Conteúdo do push sempre genérico** ("Nova mensagem do Geomis", "Alerta importante no WhatsApp"), porque passa pelos servidores do Google e da Apple. O texto real só aparece ao abrir a PWA, depois do login.
- **Quem dispara:** o `agente` (resposta pronta e alerta de WhatsApp) e, se o Messias quiser, os `lembretes`. Quem dispara depende de uma porta `NotificadorPushPort` no `shared`, sem conhecer o Firebase.
- **Feita em Next.js,** com o servidor do Next como BFF (§9.4).
- **Mesmas regras do proxy de saída** (§8.1): a PWA autenticada é um destino que restaura os valores reais.

## 10. Documentação
- `app/api/README.md`:
  - módulo `agente` na árvore, com a seção "Módulo agente" (rotas, segurança e variáveis);
  - corrigir "Sem IA e sem chave de API" e o "Fora de escopo" (WhatsApp);
  - atualizar o `Dockerfile`.
- `app/pwa/README.md` (novo): como rodar, variáveis, telas, regras do BFF e como adicionar uma tela.
- `app/interface-grafica`: não recebe nada novo; a remoção fica para a refatoração deste repositório.
- `.env.example`: `AGENTE_CHAVE_MESTRA`, `EVOLUTION_API_KEY`, `EVOLUTION_WEBHOOK_SEGREDO`, `SERVICO_TOKEN`, `SMTP_*`, `DB_*`, sem valores, com o comando para gerar cada um.
- `CLAUDE.md`: mencionar o módulo `agente` na estrutura e reforçar que credenciais nunca vão para notas.
- `docs/INDEX.md`: atualizar a linha da `api`.

## 11. Testes
- **Domínio:**
  - cifra e decifra (o IV muda a cada gravação; chave mestra errada falha);
  - `final` com 4 caracteres; validação de formato da chave;
  - regras de "importante";
  - limite de iterações e de gasto.
- **Logs:** um teste que grava e usa uma chave falsa e confere que ela **não aparece** em nenhum log nem resposta.
- **OpenRouter:** servidor HTTP falso para chat com *tools*, lista de modelos, 401, 402, 429 e timeout.
- **Provedor personalizado:**
  - servidor falso com outra URL base recebe a chamada e a chave personalizada (nunca a do OpenRouter);
  - `urlBase` com `http://`, `localhost`, `127.0.0.1`, `10.x`, `192.168.x`, `169.254.169.254` ou um host que resolve para IP interno é recusada;
  - redirecionamento não é seguido;
  - mudar a `url_base` apaga a chave;
  - o limite de chamadas por dia para o agente e avisa;
  - com dois provedores, `ativar` troca qual recebe a próxima chamada;
  - provedor de outro usuário dá 404; usuário com a chave do admin só ativa provedor `compartilhado`.
- **Proxy de saída (§8.1):**
  - o servidor falso **captura o corpo**, e nenhuma credencial cadastrada aparece em nenhum campo;
  - com o decorator desligado (bug simulado), o `GuardaFinal` bloqueia a requisição;
  - um marcador forjado em mensagem de terceiro não é restaurado;
  - envio para terceiro com marcador é bloqueado;
  - CPF inválido e número que não passa no Luhn não são mascarados; os válidos são;
  - o mesmo histórico gera os mesmos marcadores em duas requisições;
  - resultado de ferramenta com segredo é mascarado;
  - restauração no streaming com o marcador quebrado em dois pedaços.
- **Web:**
  - GET de credenciais nunca traz o valor;
  - campo desconhecido dá 400;
  - webhook do WhatsApp sem o segredo dá 401.
- **Discord:** mensagem de quem não é o dono é ignorada (testado com o adaptador isolado, sem conectar ao Discord real).
- **OAuth PKCE (api):** geração do verifier e do challenge S256; `state` errado, vencido ou de outra sessão é recusado.
- **PWA (Next):** testes de `lib/` e do `middleware.ts` (limite de requisições, cookie, headers de segurança) e validação `zod` das rotas; um teste de build confere que nenhum arquivo enviado ao navegador contém `API_URL` nem `SERVICO_TOKEN`.

## 12. Perguntas em aberto (responder antes de implementar)
Já respondidas (03/12):
- **Chave do OpenRouter:** o admin escolhe por usuário (`usa_chave_do_admin`), §9.3.
- **Acesso local da PWA:** Cloudflare Tunnel + regra de acesso, §9.1.
- **Modelo:** não há padrão fixo. Cada usuário escolhe o seu, e quem usa a chave do admin escolhe só entre os modelos liberados por ele (§9.3).
- **WhatsApp:** comandos e respostas num **grupo do Geomis**, com o prefixo `[geomis]` nas mensagens do bot (§7.2).
- **Monitoramento do WhatsApp:** só os grupos e contatos que o Messias pedir, na tabela `whatsapp_monitorado`, com CRUD (§7.2).
- **Ferramentas do agente:** chamam as rotas da própria api via HTTP local (§6.3).
- **OpenRouter:** Spring AI, com a execução automática de ferramentas desligada e o loop no nosso código (§2) (decisão de 04/12).
- **Discord:** o bot substitui o webhook (§7.1).
- **Token local:** cancelado em 04/12. Com a PWA como único front, não existe acesso sem sessão (§9.3).
- **Provedor personalizado:** entra junto com o OpenRouter (§4.1) (decisão de 04/12).

Decididas em 04/12 (§9.5 e §9.1): local só para testes e produção como fonte única; Gmail com senha de app; código em aparelho novo + aparelho confiável por 30 dias; sessão de 7 dias na PWA instalada; retenção; health check com alerta; limite de requisições; LGPD com exclusão lógica; domínio `geomis-ai.geomistechnologies.tech`. Deploy e backup ficam com o Messias.

- **Front único:** a PWA; o app desktop sai e este repositório será refatorado (04/12).
- **Acesso do Claude Code à api (04/12): token pessoal de acesso.** Criado pelo próprio usuário (rota do perfil; tela na PWA), com nome e validade de no máximo 90 dias, revogável, guardado só como hash (SHA-256), ligado ao usuário dono e enviado em `Authorization: Bearer`. Vale local e em produção (em produção, passando pelo Next como as outras chamadas). Ações críticas de conta (trocar senha, criar token, excluir conta, administração de usuários) **não** aceitam token pessoal: só sessão de login.
- **Entrega:** uma branch, um commit por etapa terminada e testada; nada é enviado ao remoto sem pedido (04/12).

Nenhuma pergunta em aberto.

## 13. Fora de escopo (por ora)
- Provedores que **não** seguem o formato da OpenAI (a porta `ModeloIA` permite adicionar depois).
- Troca automática de provedor quando um falha (fallback): por ora, a troca é manual.
- Modelo local (Ollama), embeddings/RAG vetorial (a busca nas notas começa por texto, com o índice GIN da E0c), voz, imagens e anexos.
- Excluir coisas pelo agente, enviar e-mail, acessar o Google Agenda.
- **Porta aberta no roteador** ou túnel **sem regra de acesso** (ex.: ngrok aberto). Local é só Cloudflare Tunnel + regra de acesso; produção é só Ingress → Next.
- App desktop e o fluxo atual do Claude Code neste repositório (notas em arquivo, `curl` na api local): tratados na refatoração.

## 14. Critérios de aceite
1. Sem `AGENTE_CHAVE_MESTRA`, a api sobe normalmente, e a tela mostra "chave mestra ausente" com a instrução.
2. Colo a chave do OpenRouter, clico em Testar e vejo "Conectado" com o uso e o limite. A chave **não aparece** em nenhum GET, log ou tela (só `••••` e os 4 finais).
3. Troco a chave pela tela e a próxima mensagem já usa a nova, sem reiniciar nada.
3a. **Provedores personalizados:** cadastro dois (nome, URL base, chave e modelo), testo cada um e vejo "Conectado"; clico em "Usar este" e a conversa passa a usar o escolhido, com o mesmo mascaramento de segredos. Uma URL `http://` ou que aponta para a rede interna é recusada ao salvar.
4. Escolho um modelo da lista (só os com ferramentas) e converso pela tela Conversa.
5. "Cria uma tarefa no guardian pra revisar a GMUD" cria a tarefa, e ela aparece no board.
6. Pelo Discord, eu converso com o bot. Outra pessoa escrevendo no canal é ignorada.
7. **WhatsApp:**
    - leio o QR na tela Canais e o WhatsApp conecta;
    - minhas mensagens **não** ficam marcadas como lidas no celular;
    - um grupo que **não** está na tabela de monitorados é ignorado;
    - peço "monitora o grupo X" e ele entra na tabela, e uma mensagem importante dele gera um alerta `[geomis] …` no grupo do Geomis;
    - peço "para de monitorar o grupo X" e ele sai;
    - escrevo no grupo do Geomis e ele responde com `[geomis] …`, **sem responder às próprias mensagens** (sem loop).
8. Um pedido de enviar WhatsApp para outra pessoa só sai depois da minha confirmação.
9. Ao atingir o limite de gasto diário, o agente para e avisa.
10. Colo na Conversa um texto com um token falso (ex.: `ghp_…`) e meu CPF:
    - o corpo enviado ao OpenRouter (visto no log sanitizado) tem só `[[SEGREDO_…]]`;
    - a tela Conversa mostra os valores reais e o aviso "🛡 2 segredos mascarados";
    - no Discord aparece só o marcador.
11. **Escada de espera:**
    - erro a senha 5 vezes e a 6ª tentativa é recusada com a mesma mensagem genérica, mesmo com a senha certa, até passarem 5 minutos;
    - tentativas durante a espera não aumentam o contador;
    - com 15 erros, chega o alerta no WhatsApp; respondo BLOQUEAR e aquele IP não consegue mais entrar, mas eu, de outro IP, continuo entrando;
    - **BFF:** chamada direta à api Java sem `X-Servico-Token` dá 401; com o token mas sem sessão válida, também 401 (exceto login e código); a URL da api Java e o `SERVICO_TOKEN` não aparecem em nenhum arquivo enviado ao navegador; o cookie de sessão tem `HttpOnly`, `Secure` e `SameSite=Strict`;
    - **isolamento:** logado como o usuário B, não vejo nenhuma tarefa, lembrete, conversa ou credencial do usuário A, e tentar acessar pelo id dá 404;
    - a tela de login não tem "cadastre-se";
    - pela tela Usuários, crio um usuário, ele recebe o código por e-mail e define a própria senha.
12. Instalo a PWA no celular, faço login e converso com o Geomis; no computador, uso as mesmas telas pelo navegador (Tarefas, Lembretes, Notas, Conexão).
    - Em produção, o acesso é por `https://geomis-ai.geomistechnologies.tech`; localmente (teste), pelo Cloudflare Tunnel com regra de acesso.
    - Sem login, nenhuma rota da PWA responde.
    - A api nunca é alcançável de fora: nem pelo túnel, nem pelo Ingress.
    - Um usuário com `usa_chave_do_admin=true` conversa usando a chave do admin, só com os modelos liberados, e para ao atingir o próprio limite de gasto.
13. Todos os testes passam (api via Docker e PWA via `npm test`).
