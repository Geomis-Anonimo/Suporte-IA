"use server";

import { redirect } from "next/navigation";
import { z } from "zod";
import { ErroDaApi } from "@/lib/api";
import { api } from "@/lib/sessao";
import type { Conversa, RespostaDoAgente } from "@/lib/tipos";

/** Acoes da Conversa. Cada uma confere a sessao (via api()), porque Server Actions podem ser chamadas por POST direto. */

export async function novaConversa() {
  const c = await api<Conversa>("/api/agente/conversas", { metodo: "POST", corpo: {} });
  redirect(`/conversa?id=${c.id}`);
}

export type ResultadoEnvio = { ok: true; resposta: RespostaDoAgente } | { ok: false; erro: string };

const ENVIO = z.object({ conversaId: z.number().int().positive(), texto: z.string().trim().min(1).max(8000) });

export async function enviarMensagem(conversaId: number, texto: string): Promise<ResultadoEnvio> {
  const dados = ENVIO.safeParse({ conversaId, texto });
  if (!dados.success) return { ok: false, erro: "Mensagem vazia ou longa demais (até 8000 caracteres)." };
  try {
    const resposta = await api<RespostaDoAgente>(`/api/agente/conversas/${dados.data.conversaId}/mensagens`, {
      metodo: "POST",
      corpo: { texto: dados.data.texto },
    });
    return { ok: true, resposta };
  } catch (e) {
    if (e instanceof ErroDaApi) return { ok: false, erro: e.message };
    throw e;
  }
}
