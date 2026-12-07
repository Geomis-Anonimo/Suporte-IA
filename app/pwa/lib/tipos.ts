/** Formatos das respostas da api usados pelas telas (so o que a tela precisa). */

export type Conta = { id: number; nome: string; email: string; papel: "ADMIN" | "USUARIO"; usaChaveDoAdmin: boolean };

export type LoginResposta = {
  resultado: "ENTROU" | "CODIGO_ENVIADO";
  sessao?: string;
  expiraEm?: string;
  aparelho?: string;
  desafio?: string;
};

export type Conversa = { id: number; canal: string; titulo: string | null; criadaEm: string; atualizadaEm: string };

export type Mensagem = {
  id: number;
  papel: "USUARIO" | "ASSISTENTE" | "FERRAMENTA";
  texto: string;
  ferramentas: string[];
  ferramenta: string | null;
  criadaEm: string;
};

export type Acao = { ferramenta: string; ok: boolean; resumo: string };

export type RespostaDoAgente = { mensagem: Mensagem; acoes: Acao[]; segredosMascarados: number };

export type Status = "A_FAZER" | "FAZENDO" | "BLOQUEADO" | "FEITO";
export type Contagem = Partial<Record<Status, number>>;

export type Squad = { id: number; slug: string; nome: string; ordem: number; arquivado: boolean; contagem: Contagem };

export type Projeto = { id: number; squadId: number; slug: string; nome: string; arquivado: boolean; contagem: Contagem };

export type Tarefa = {
  id: number;
  squadId: number;
  projetoId: number | null;
  projetoNome: string | null;
  titulo: string;
  descricao: string | null;
  status: Status;
  motivoBloqueio: string | null;
  prioridade: "ALTA" | "MEDIA" | "BAIXA";
  tags: string[];
  link: string | null;
  concluidaEm: string | null;
};

export type Recorrencia = {
  tipo: "UNICA" | "DIARIA" | "SEMANAL" | "MENSAL";
  dataHora: string | null;
  hora: string | null;
  diaSemana: string | null;
  diaMes: number | null;
};

export type Lembrete = {
  id: number;
  titulo: string;
  mensagem: string | null;
  recorrencia: Recorrencia;
  antecedenciaMin: number;
  proximaOcorrencia: string | null;
  ativo: boolean;
};

export type ResumoNota = {
  id: number;
  caminho: string;
  tipo: string;
  squad: string | null;
  projeto: string | null;
  titulo: string;
  data: string | null;
  tags: string[];
  trecho: string | null;
};

export type Nota = ResumoNota & { conteudoMd: string; versao: number; atualizadoEm: string };

export type ArvoreSquad = { squad: string | null; notas: ResumoNota[]; projetos: { projeto: string; notas: ResumoNota[] }[] };

export type TipoProvedor = "OPENROUTER" | "ANTHROPIC" | "OPENAI" | "GEMINI" | "PERSONALIZADO";

export type Provedor = {
  id: number;
  tipo: TipoProvedor;
  nome: string;
  urlBase: string;
  modelo: string | null;
  temChave: boolean;
  chave: string | null;
  limiteChamadasDia: number | null;
  ativo: boolean;
  ultimoTesteOk: boolean | null;
};

export type ModeloDisponivel = { id: string; nome: string; entradaPorMilhaoUsd: number | null; saidaPorMilhaoUsd: number | null };

export type Sessao = { id: number; criadaEm: string; ultimoUsoEm: string; expiraEm: string; ip: string | null; userAgent: string | null };
export type Aparelho = { id: number; nome: string | null; criadoEm: string; expiraEm: string };
export type TokenPessoal = { id: number; nome: string; prefixo: string; criadoEm: string; expiraEm: string; ultimoUsoEm: string | null; revogadoEm: string | null };

export type Usuario = {
  id: number;
  nome: string;
  email: string;
  papel: "ADMIN" | "USUARIO";
  ativo: boolean;
  usaChaveDoAdmin: boolean;
  senhaDefinida: boolean;
  ultimoAcessoEm: string | null;
  excluidoEm: string | null;
};
export type IpBloqueado = { ip: string; motivo: string; bloqueadoEm: string };

export type EstadoDiscord = { botLigado: boolean; nomeDoBot: string | null; vinculado: boolean };

export type SituacaoWhatsapp = {
  estado: "CONECTADO" | "AGUARDANDO_QR" | "DESCONECTADO";
  grupoGeomisJid: string | null;
  grupoGeomisNome: string | null;
  palavrasChave: string;
};
export type GrupoWhatsapp = { jid: string; nome: string };
export type Monitorado = {
  id: number;
  jid: string;
  nome: string;
  tipo: "GRUPO" | "CONTATO";
  modo: "TODAS" | "IMPORTANTES";
  ativo: boolean;
  criadoEm: string;
};
