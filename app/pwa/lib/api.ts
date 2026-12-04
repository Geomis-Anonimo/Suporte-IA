import "server-only";

/**
 * Cliente da api, usado SO no servidor do Next (o import "server-only" quebra o build se alguem tentar usar no
 * navegador). Toda chamada leva o token de servico e, quando ha login, a sessao do usuario. O endereco da api e o
 * token de servico nunca chegam ao navegador.
 */

const API_URL = process.env.API_URL ?? "";
const SERVICO_TOKEN = process.env.SERVICO_TOKEN ?? "";

/** Erro da api ja traduzido: {@code status} HTTP e a mensagem {"erro"} (sempre um texto fixo do servidor). */
export class ErroDaApi extends Error {
  constructor(
    readonly status: number,
    mensagem: string,
  ) {
    super(mensagem);
  }
}

export type Opcoes = {
  metodo?: "GET" | "POST" | "PUT" | "DELETE";
  corpo?: unknown;
  /** Token opaco da sessao (do cookie HttpOnly). */
  sessao?: string;
  /** IP do cliente, quando o proxy da frente for confiavel (ver ipDoCliente em lib/sessao.ts). */
  ip?: string;
  userAgent?: string;
};

export async function chamarApi<T>(caminho: string, opcoes: Opcoes = {}): Promise<T> {
  if (!API_URL) throw new Error("API_URL nao configurada");
  const cabecalhos: Record<string, string> = { Accept: "application/json" };
  if (SERVICO_TOKEN) cabecalhos["X-Servico-Token"] = SERVICO_TOKEN;
  if (opcoes.sessao) cabecalhos["Authorization"] = `Bearer ${opcoes.sessao}`;
  if (opcoes.ip) cabecalhos["X-Ip-Cliente"] = opcoes.ip;
  if (opcoes.userAgent) cabecalhos["User-Agent"] = opcoes.userAgent.slice(0, 200);
  if (opcoes.corpo !== undefined) cabecalhos["Content-Type"] = "application/json";

  const resposta = await fetch(`${API_URL}${caminho}`, {
    method: opcoes.metodo ?? "GET",
    headers: cabecalhos,
    body: opcoes.corpo === undefined ? undefined : JSON.stringify(opcoes.corpo),
    cache: "no-store",
    redirect: "error",
    signal: AbortSignal.timeout(120_000),
  });
  if (resposta.status === 204) return undefined as T;
  const texto = await resposta.text();
  const dados = texto ? JSON.parse(texto) : undefined;
  if (!resposta.ok) {
    const mensagem = typeof dados?.erro === "string" ? dados.erro : "Algo deu errado. Tente de novo.";
    throw new ErroDaApi(resposta.status, mensagem);
  }
  return dados as T;
}
