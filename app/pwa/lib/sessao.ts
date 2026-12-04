import "server-only";
import { cookies, headers } from "next/headers";
import { redirect } from "next/navigation";
import { chamarApi, ErroDaApi, type Opcoes } from "@/lib/api";
import { COOKIE_APARELHO, COOKIE_DESAFIO, COOKIE_SESSAO, ipDoCliente } from "@/lib/cliente";

/**
 * Sessao do usuario no BFF. O cookie guarda so o token opaco criado pela api (HttpOnly, Secure, SameSite=Strict,
 * prefixo __Host-: so este dominio, sem Domain, Path=/). O JavaScript do navegador nunca le o token.
 */

const BASE = { httpOnly: true, secure: true, sameSite: "strict" as const, path: "/" };
const TRINTA_DIAS = 30 * 24 * 60 * 60;

/** Contexto da requisicao para a api: IP (so de proxy confiavel) e navegador. */
export async function origem(): Promise<Pick<Opcoes, "ip" | "userAgent">> {
  const h = await headers();
  return { ip: ipDoCliente(h), userAgent: h.get("user-agent") ?? undefined };
}

export async function lerSessao(): Promise<string | undefined> {
  return (await cookies()).get(COOKIE_SESSAO)?.value;
}

/** So em Server Actions/Route Handlers. A validade real (inatividade) e controlada pela api. */
export async function gravarSessao(token: string, aparelho?: string) {
  const c = await cookies();
  c.set(COOKIE_SESSAO, token, { ...BASE, maxAge: TRINTA_DIAS });
  if (aparelho) c.set(COOKIE_APARELHO, aparelho, { ...BASE, maxAge: TRINTA_DIAS });
  c.delete(COOKIE_DESAFIO);
}

export async function apagarSessao() {
  (await cookies()).delete(COOKIE_SESSAO);
}

export async function lerAparelho(): Promise<string | undefined> {
  return (await cookies()).get(COOKIE_APARELHO)?.value;
}

/** O desafio do passo do codigo fica num cookie HttpOnly de 10 minutos (nunca na URL). */
export async function gravarDesafio(desafio: string) {
  (await cookies()).set(COOKIE_DESAFIO, desafio, { ...BASE, maxAge: 10 * 60 });
}

export async function lerDesafio(): Promise<string | undefined> {
  return (await cookies()).get(COOKIE_DESAFIO)?.value;
}

/**
 * Chamada a api como o usuario logado. Sem sessao, ou com a sessao vencida (401), manda para a entrada.
 * Use em Server Components e Server Actions; cada Server Action confere a sessao por aqui (pode ser chamada por POST
 * direto, sem passar pela tela).
 */
export async function api<T>(caminho: string, opcoes: Omit<Opcoes, "sessao"> = {}): Promise<T> {
  const sessao = await lerSessao();
  if (!sessao) redirect("/entrar");
  try {
    return await chamarApi<T>(caminho, { ...opcoes, ...(await origem()), sessao });
  } catch (e) {
    if (e instanceof ErroDaApi && e.status === 401) redirect("/sair?motivo=expirou");
    throw e;
  }
}
