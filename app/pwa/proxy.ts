import { NextResponse, type NextRequest } from "next/server";
import { COOKIE_SESSAO, ipDoCliente } from "@/lib/cliente";

/**
 * Porta de entrada de toda requisicao da PWA (o antigo "middleware"):
 *  1. limite de requisicoes por IP/sessao (em memoria: vale com 1 replica do Next; o Ingress limita por IP antes);
 *  2. sem cookie de sessao, so as telas de entrada abrem (o resto vai para /entrar);
 *  3. CSP com nonce por requisicao (o Next aplica o nonce nos proprios scripts).
 * A validade da sessao e conferida pela api a cada chamada; aqui so se olha se o cookie existe.
 */

const PUBLICAS = ["/entrar", "/primeiro-acesso", "/manifest.webmanifest", "/sw.js", "/offline"];

/** Limites por minuto. A escada de espera do login continua na api; isto e so contra abuso de volume. */
const LIMITES = { geral: 120, conversa: 20, entrada: 10 } as const;
const JANELA_MS = 60_000;
const contadores = new Map<string, { inicio: number; total: number }>();

function estourou(chave: string, limite: number): boolean {
  const agora = Date.now();
  const atual = contadores.get(chave);
  if (!atual || agora - atual.inicio > JANELA_MS) {
    contadores.set(chave, { inicio: agora, total: 1 });
    if (contadores.size > 50_000) contadores.clear(); // nunca cresce sem limite
    return false;
  }
  atual.total += 1;
  return atual.total > limite;
}

function balde(request: NextRequest): keyof typeof LIMITES {
  const { pathname } = request.nextUrl;
  if (request.method === "POST" && PUBLICAS.some((p) => pathname.startsWith(p))) return "entrada";
  if (request.method === "POST" && pathname.startsWith("/conversa")) return "conversa";
  return "geral";
}

/** {@code https}: a requisicao chegou por HTTPS (direto ou pelo proxy da frente); so entao pede upgrade dos recursos. */
function politica(nonce: string, https: boolean): string {
  const dev = process.env.NODE_ENV === "development";
  return [
    "default-src 'self'",
    `script-src 'self' 'nonce-${nonce}' 'strict-dynamic'${dev ? " 'unsafe-eval'" : ""}`,
    `style-src 'self' 'nonce-${nonce}'`,
    "img-src 'self' data:",
    "font-src 'self'",
    "connect-src 'self'",
    "object-src 'none'",
    "base-uri 'self'",
    "form-action 'self'",
    "frame-ancestors 'none'",
    "manifest-src 'self'",
    "worker-src 'self'",
    ...(https ? ["upgrade-insecure-requests"] : []),
  ].join("; ");
}

export function proxy(request: NextRequest) {
  const sessao = request.cookies.get(COOKIE_SESSAO)?.value;
  const qual = balde(request);
  const quem = sessao ? `s:${sessao.slice(0, 16)}` : `ip:${ipDoCliente(request.headers) ?? "local"}`;
  if (estourou(`${qual}:${quem}`, LIMITES[qual])) {
    return new NextResponse("Muitas requisicoes. Aguarde um pouco.", { status: 429, headers: { "Retry-After": "60" } });
  }

  const { pathname } = request.nextUrl;
  if (!sessao && !PUBLICAS.some((p) => pathname === p || pathname.startsWith(`${p}/`))) {
    return NextResponse.redirect(new URL("/entrar", request.url));
  }

  const nonce = Buffer.from(crypto.randomUUID()).toString("base64");
  const https = request.nextUrl.protocol === "https:" || request.headers.get("x-forwarded-proto") === "https";
  const csp = politica(nonce, https);
  const cabecalhos = new Headers(request.headers);
  cabecalhos.set("x-nonce", nonce);
  cabecalhos.set("Content-Security-Policy", csp);
  const resposta = NextResponse.next({ request: { headers: cabecalhos } });
  resposta.headers.set("Content-Security-Policy", csp);
  return resposta;
}

export const config = {
  matcher: [
    {
      source: "/((?!_next/static|_next/image|icon.svg|icone-192.png|icone-512.png|apple-touch-icon.png).*)",
      missing: [
        { type: "header", key: "next-router-prefetch" },
        { type: "header", key: "purpose", value: "prefetch" },
      ],
    },
  ],
};
