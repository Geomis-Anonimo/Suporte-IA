import { NextResponse, type NextRequest } from "next/server";
import { COOKIE_SESSAO } from "@/lib/cliente";

/**
 * Sessao vencida (a api respondeu 401): apaga o cookie e volta para a entrada. So apaga o cookie local; encerrar a
 * sessao na api e feito pelo botao "Sair" (Server Action, POST).
 */
export function GET(request: NextRequest) {
  const resposta = NextResponse.redirect(new URL("/entrar?motivo=expirou", request.url));
  resposta.cookies.delete(COOKIE_SESSAO);
  return resposta;
}
