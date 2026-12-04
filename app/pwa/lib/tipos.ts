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
