"use server";

import { redirect } from "next/navigation";
import { z } from "zod";
import { ErroDaApi } from "@/lib/api";
import { executar, numero, texto, type Estado } from "@/lib/acao";
import { api, apagarSessao } from "@/lib/sessao";

/**
 * Perfil: senha, sessoes, aparelhos e tokens pessoais. Acoes criticas (trocar senha, criar token, excluir conta) pedem
 * a senha atual, conferida pela api.
 */

/** A api encerra todas as sessoes ao trocar a senha: apaga o cookie e volta para a entrada. */
export async function trocarSenha(_: Estado, form: FormData): Promise<Estado> {
  const dados = z
    .object({ senhaAtual: z.string().min(1), novaSenha: z.string().min(12).max(128), confirmacao: z.string() })
    .safeParse({ senhaAtual: form.get("senhaAtual"), novaSenha: form.get("novaSenha"), confirmacao: form.get("confirmacao") });
  if (!dados.success) return { erro: "Informe a senha atual e uma nova com 12 caracteres ou mais." };
  if (dados.data.novaSenha !== dados.data.confirmacao) return { erro: "As senhas não conferem." };
  try {
    await api("/api/conta/senha", { metodo: "PUT", corpo: { senhaAtual: dados.data.senhaAtual, novaSenha: dados.data.novaSenha } });
  } catch (e) {
    if (e instanceof ErroDaApi) return { erro: e.message };
    throw e;
  }
  await apagarSessao();
  redirect("/entrar");
}

export async function encerrarSessao(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  if (!id) return { erro: "Sessão inválida." };
  return executar("/perfil", async () => {
    await api(`/api/conta/sessoes/${id}`, { metodo: "DELETE" });
  }, "Sessão encerrada.");
}

export async function esquecerAparelho(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  if (!id) return { erro: "Aparelho inválido." };
  return executar("/perfil", async () => {
    await api(`/api/conta/aparelhos/${id}`, { metodo: "DELETE" });
  }, "Aparelho esquecido: ele vai pedir código de novo.");
}

/** O valor do token volta uma unica vez (campo dado) e nao fica guardado em lugar nenhum da PWA. */
export async function criarToken(_: Estado, form: FormData): Promise<Estado> {
  const dados = z
    .object({ senhaAtual: z.string().min(1), nome: z.string().min(1).max(60), dias: z.number().int().min(1).max(90) })
    .safeParse({ senhaAtual: form.get("senhaAtual"), nome: texto(form, "nome"), dias: numero(form, "dias") });
  if (!dados.success) return { erro: "Informe nome, validade (1 a 90 dias) e a senha atual." };
  return executar("/perfil", async () => {
    const r = await api<{ token: string }>("/api/conta/tokens", { metodo: "POST", corpo: dados.data });
    return r.token;
  }, "Token criado.");
}

export async function revogarToken(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  if (!id) return { erro: "Token inválido." };
  return executar("/perfil", async () => {
    await api(`/api/conta/tokens/${id}`, { metodo: "DELETE" });
  }, "Token revogado.");
}

/** Codigo de uso unico (10 min) para mandar ao bot por DM; aparece uma vez so (campo dado). */
export async function gerarCodigoDiscord(): Promise<Estado> {
  return executar("/perfil", async () => {
    const r = await api<{ codigo: string }>("/api/agente/discord/codigo", { metodo: "POST" });
    return `vincular ${r.codigo}`;
  }, "Código gerado (vale 10 minutos).");
}

export async function desvincularDiscord(): Promise<Estado> {
  return executar("/perfil", async () => {
    await api("/api/agente/discord", { metodo: "DELETE" });
  }, "Discord desvinculado: o bot não fala mais com você.");
}

/** Exclusao logica (LGPD): a conta para de entrar e os dados ficam guardados. */
export async function excluirConta(_: Estado, form: FormData): Promise<Estado> {
  const senhaAtual = form.get("senhaAtual");
  if (typeof senhaAtual !== "string" || !senhaAtual) return { erro: "Informe a senha atual." };
  if (texto(form, "confirmo") !== "EXCLUIR") return { erro: "Digite EXCLUIR para confirmar." };
  try {
    await api("/api/conta", { metodo: "DELETE", corpo: { senhaAtual } });
  } catch (e) {
    if (e instanceof ErroDaApi) return { erro: e.message };
    throw e;
  }
  await apagarSessao();
  redirect("/entrar");
}
