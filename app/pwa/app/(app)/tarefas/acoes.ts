"use server";

import { z } from "zod";
import { executar, numero, texto, type Estado } from "@/lib/acao";
import { api } from "@/lib/sessao";

/** Acoes do board. Cada uma confere a sessao (api()); a validacao de regra (motivo, squad do projeto...) e da api. */

const STATUS = z.enum(["A_FAZER", "FAZENDO", "BLOQUEADO", "FEITO"]);
const PRIORIDADE = z.enum(["ALTA", "MEDIA", "BAIXA"]);

export async function criarTarefa(_: Estado, form: FormData): Promise<Estado> {
  const dados = z
    .object({ squadId: z.number().int().positive(), titulo: z.string().min(1).max(200), prioridade: PRIORIDADE.optional() })
    .safeParse({ squadId: numero(form, "squadId"), titulo: texto(form, "titulo"), prioridade: texto(form, "prioridade") });
  if (!dados.success) return { erro: "Informe o título (até 200 caracteres)." };
  return executar("/tarefas", async () => {
    await api("/api/tarefas", { metodo: "POST", corpo: dados.data });
  }, "Tarefa criada.");
}

export async function moverTarefa(_: Estado, form: FormData): Promise<Estado> {
  const dados = z
    .object({ id: z.number().int().positive(), status: STATUS, motivoBloqueio: z.string().max(500).optional() })
    .safeParse({ id: numero(form, "id"), status: texto(form, "status"), motivoBloqueio: texto(form, "motivo") });
  if (!dados.success) return { erro: "Escolha a coluna." };
  const { id, ...corpo } = dados.data;
  return executar("/tarefas", async () => {
    await api(`/api/tarefas/${id}/mover`, { metodo: "POST", corpo });
  }, "Movida.");
}

export async function criarSquad(_: Estado, form: FormData): Promise<Estado> {
  const dados = z
    .object({ slug: z.string().regex(/^[a-z0-9_-]{1,60}$/, "slug: minúsculas, números, - e _"), nome: z.string().min(1).max(100) })
    .safeParse({ slug: texto(form, "slug"), nome: texto(form, "nome") });
  if (!dados.success) return { erro: dados.error.issues[0]?.message ?? "Dados inválidos." };
  return executar("/tarefas", async () => {
    await api("/api/squads", { metodo: "POST", corpo: dados.data });
  }, "Squad criado.");
}
