"use server";

import { z } from "zod";
import { executar, numero, texto, type Estado } from "@/lib/acao";
import { api } from "@/lib/sessao";

const DIAS = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"] as const;

const NOVO = z.object({
  titulo: z.string().min(1).max(200),
  mensagem: z.string().max(4000).optional(),
  antecedenciaMin: z.number().int().min(0).max(1440).optional(),
  recorrencia: z.discriminatedUnion("tipo", [
    z.object({ tipo: z.literal("UNICA"), dataHora: z.string().regex(/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/, "Informe data e hora.") }),
    z.object({ tipo: z.literal("DIARIA"), hora: z.string().regex(/^\d{2}:\d{2}$/, "Informe a hora.") }),
    z.object({ tipo: z.literal("SEMANAL"), hora: z.string().regex(/^\d{2}:\d{2}$/, "Informe a hora."), diaSemana: z.enum(DIAS) }),
    z.object({ tipo: z.literal("MENSAL"), hora: z.string().regex(/^\d{2}:\d{2}$/, "Informe a hora."), diaMes: z.number().int().min(1).max(31) }),
  ]),
});

export async function criarLembrete(_: Estado, form: FormData): Promise<Estado> {
  const tipo = texto(form, "tipo");
  const dados = NOVO.safeParse({
    titulo: texto(form, "titulo"),
    mensagem: texto(form, "mensagem"),
    antecedenciaMin: numero(form, "antecedencia"),
    recorrencia: { tipo, dataHora: texto(form, "dataHora"), hora: texto(form, "hora"), diaSemana: texto(form, "diaSemana"), diaMes: numero(form, "diaMes") },
  });
  if (!dados.success) return { erro: dados.error.issues[0]?.message ?? "Confira os campos." };
  const r = dados.data.recorrencia;
  const recorrencia = r.tipo === "UNICA" ? { ...r, dataHora: `${r.dataHora}:00` } : r;
  return executar("/lembretes", async () => {
    await api("/api/lembretes", { metodo: "POST", corpo: { ...dados.data, recorrencia } });
  }, "Lembrete criado.");
}

export async function excluirLembrete(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  if (!id) return { erro: "Lembrete inválido." };
  return executar("/lembretes", async () => {
    await api(`/api/lembretes/${id}`, { metodo: "DELETE" });
  }, "Excluído.");
}

export async function testarLembrete(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  if (!id) return { erro: "Lembrete inválido." };
  return executar("/lembretes", async () => {
    await api(`/api/lembretes/${id}/testar`, { metodo: "POST" });
  }, "Aviso de teste enviado.");
}
