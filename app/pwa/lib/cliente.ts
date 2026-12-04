/**
 * Coisas do lado do servidor que o proxy.ts tambem usa (sem "server-only" porque o proxy roda fora do React).
 * Nada aqui pode ir para o navegador: so e importado por proxy.ts e por lib/sessao.ts.
 */

export const COOKIE_SESSAO = "__Host-geomis_sessao";
export const COOKIE_APARELHO = "__Host-geomis_aparelho";
export const COOKIE_DESAFIO = "__Host-geomis_desafio";

/**
 * IP do cliente. So e lido do cabecalho que o proxy da frente escreve (CABECALHO_IP: "cf-connecting-ip" atras do
 * Cloudflare Tunnel, ou "x-forwarded-for" atras do Ingress). Sem essa configuracao, nao se confia em cabecalho
 * nenhum (qualquer um poderia forjar) e a api usa o IP da conexao.
 */
export function ipDoCliente(cabecalhos: Headers): string | undefined {
  const nome = process.env.CABECALHO_IP?.trim().toLowerCase();
  if (!nome) return undefined;
  const valor = cabecalhos.get(nome)?.split(",")[0]?.trim();
  return valor && /^[0-9A-Fa-f:.]{2,45}$/.test(valor) ? valor : undefined;
}
