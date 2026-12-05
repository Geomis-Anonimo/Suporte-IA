"use server";

import { redirect } from "next/navigation";
import { z } from "zod";
import { executar, numero, texto, type Estado } from "@/lib/acao";
import { ErroDaApi } from "@/lib/api";
import { api } from "@/lib/sessao";
import type { Nota } from "@/lib/tipos";

/** Acoes das notas. A api recusa nota com segredo, caminho fora do padrao e edicao sobre versao antiga (409). */

const CONTEUDO = z.string().max(1_000_000);

export async function criarNota(_: Estado, form: FormData): Promise<Estado> {
  const dados = z
    .object({ caminho: z.string().min(4).max(300), conteudoMd: CONTEUDO })
    .safeParse({ caminho: texto(form, "caminho"), conteudoMd: form.get("conteudo") ?? "" });
  if (!dados.success) return { erro: "Informe o caminho (ex.: guardian/projects/x/reunioes/2026-12-05-assunto.md)." };
  let nota: Nota;
  try {
    nota = await api<Nota>("/api/docs", { metodo: "POST", corpo: dados.data });
  } catch (e) {
    if (e instanceof ErroDaApi) return { erro: e.message };
    throw e;
  }
  redirect(`/notas/${nota.id}`);
}

export async function salvarNota(_: Estado, form: FormData): Promise<Estado> {
  const dados = z
    .object({ id: z.number().int().positive(), versao: z.number().int().positive(), conteudoMd: CONTEUDO })
    .safeParse({ id: numero(form, "id"), versao: numero(form, "versao"), conteudoMd: form.get("conteudo") ?? "" });
  if (!dados.success) return { erro: "Dados inválidos." };
  const { id, ...corpo } = dados.data;
  return executar(`/notas/${id}`, async () => {
    await api(`/api/docs/${id}`, { metodo: "PUT", corpo });
  }, "Salvo. A versão anterior ficou no histórico.");
}

export async function excluirNota(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  if (!id) return { erro: "Nota inválida." };
  try {
    await api(`/api/docs/${id}`, { metodo: "DELETE" });
  } catch (e) {
    if (e instanceof ErroDaApi) return { erro: e.message };
    throw e;
  }
  redirect("/notas");
}
