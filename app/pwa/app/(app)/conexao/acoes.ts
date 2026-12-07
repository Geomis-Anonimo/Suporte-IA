"use server";

import { z } from "zod";
import { executar, numero, texto, type Estado } from "@/lib/acao";
import { api } from "@/lib/sessao";

/**
 * Provedores de IA. A chave vai direto para a api (que guarda cifrada) e nunca volta para o navegador: a resposta
 * mostra so os 4 ultimos caracteres. Endereco interno e http sao recusados pela api.
 */

export async function criarProvedor(_: Estado, form: FormData): Promise<Estado> {
  const dados = z
    .object({
      tipo: z.enum(["OPENROUTER", "ANTHROPIC", "OPENAI", "GEMINI", "PERSONALIZADO"]),
      nome: z.string().min(1).max(60),
      urlBase: z.string().max(300).optional(),
      modelo: z.string().max(200).optional(),
      limiteChamadasDia: z.number().int().positive().optional(),
    })
    .safeParse({
      tipo: texto(form, "tipo"),
      nome: texto(form, "nome"),
      urlBase: texto(form, "urlBase"),
      modelo: texto(form, "modelo"),
      limiteChamadasDia: numero(form, "limite"),
    });
  if (!dados.success) return { erro: "Confira o tipo e o nome." };
  return executar("/conexao", async () => {
    await api("/api/agente/provedores", { metodo: "POST", corpo: dados.data });
  }, "Provedor criado. Agora cadastre a chave.");
}

export async function definirChave(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  const chave = texto(form, "chave");
  if (!id || !chave || chave.length > 500) return { erro: "Cole a chave." };
  return executar("/conexao", async () => {
    await api(`/api/agente/provedores/${id}/chave`, { metodo: "PUT", corpo: { chave } });
  }, "Chave guardada (cifrada).");
}

/** Troca o modelo mantendo o limite atual (os campos nulos do resto ficam como estao). */
export async function definirModelo(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  const modelo = texto(form, "modelo");
  if (!id || !modelo || modelo.length > 200) return { erro: "Escolha o modelo." };
  return executar("/conexao", async () => {
    await api(`/api/agente/provedores/${id}`, {
      metodo: "PUT",
      corpo: { modelo, limiteChamadasDia: numero(form, "limite") },
    });
  }, "Modelo salvo.");
}

export async function ativarProvedor(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  if (!id) return { erro: "Provedor inválido." };
  return executar("/conexao", async () => {
    await api(`/api/agente/provedores/${id}/ativar`, { metodo: "POST" });
  }, "Este é o provedor ativo agora.");
}

export async function testarProvedor(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  if (!id) return { erro: "Provedor inválido." };
  const r = await api<{ ok: boolean; detalhe: string; usoUsd: number | null; limiteUsd: number | null }>(
    `/api/agente/provedores/${id}/testar`, { metodo: "POST" });
  const uso = r.usoUsd != null ? ` Uso: US$ ${r.usoUsd}${r.limiteUsd != null ? ` de US$ ${r.limiteUsd}` : ""}.` : "";
  return r.ok ? { aviso: `${r.detalhe}.${uso}` } : { erro: r.detalhe };
}

export async function removerProvedor(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  if (!id) return { erro: "Provedor inválido." };
  return executar("/conexao", async () => {
    await api(`/api/agente/provedores/${id}`, { metodo: "DELETE" });
  }, "Removido.");
}
