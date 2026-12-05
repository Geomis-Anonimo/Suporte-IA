"use server";

import { z } from "zod";
import { executar, numero, texto, type Estado } from "@/lib/acao";
import { api } from "@/lib/sessao";

/** WhatsApp: conexao por QR, grupo do Geomis, palavras-chave e monitorados. A regra e toda da api. */

const JID = z.string().regex(/^[0-9-]{5,40}@(g\.us|s\.whatsapp\.net|lid)$/);

/** O QR (data URL de imagem) volta no campo dado; a tela mostra como imagem. */
export async function conectarWhatsapp(): Promise<Estado> {
  return executar("/canais", async () => {
    const r = await api<{ qrcode: string | null }>("/api/agente/whatsapp/conectar", { metodo: "POST" });
    return r.qrcode ?? undefined;
  }, "Abra o WhatsApp no celular > Aparelhos conectados > Conectar aparelho e leia o QR. Depois atualize a página.");
}

export async function desconectarWhatsapp(): Promise<Estado> {
  return executar("/canais", async () => {
    await api("/api/agente/whatsapp/desconectar", { metodo: "POST" });
  }, "WhatsApp desconectado.");
}

/** O valor do select vem como "jid|nome" (o nome so serve de rotulo). */
function grupoEscolhido(form: FormData): { jid: string; nome: string } | null {
  const [jid, ...nome] = (texto(form, "grupo") ?? "").split("|");
  return JID.safeParse(jid).success ? { jid, nome: nome.join("|").slice(0, 100) } : null;
}

export async function definirGrupoGeomis(_: Estado, form: FormData): Promise<Estado> {
  const grupo = grupoEscolhido(form);
  if (!grupo) return { erro: "Escolha um grupo." };
  return executar("/canais", async () => {
    await api("/api/agente/whatsapp/grupo-geomis", { metodo: "PUT", corpo: grupo });
  }, "Grupo do Geomis salvo: converse com ele por lá.");
}

export async function salvarPalavras(_: Estado, form: FormData): Promise<Estado> {
  const palavras = (texto(form, "palavras") ?? "").slice(0, 1000);
  return executar("/canais", async () => {
    await api("/api/agente/whatsapp/palavras-chave", { metodo: "PUT", corpo: { palavras } });
  }, "Palavras-chave salvas.");
}

export async function monitorar(_: Estado, form: FormData): Promise<Estado> {
  const grupo = grupoEscolhido(form);
  const modo = z.enum(["TODAS", "IMPORTANTES"]).safeParse(texto(form, "modo"));
  if (!grupo || !modo.success) return { erro: "Escolha o grupo e o modo." };
  return executar("/canais", async () => {
    await api("/api/agente/whatsapp/monitorados", { metodo: "POST", corpo: { ...grupo, modo: modo.data } });
  }, "Monitorando.");
}

export async function alterarMonitorado(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  const ativo = texto(form, "ativo");
  const modo = texto(form, "modo");
  if (!id) return { erro: "Monitorado inválido." };
  const corpo: Record<string, unknown> = {};
  if (ativo === "true" || ativo === "false") corpo.ativo = ativo === "true";
  if (modo === "TODAS" || modo === "IMPORTANTES") corpo.modo = modo;
  return executar("/canais", async () => {
    await api(`/api/agente/whatsapp/monitorados/${id}`, { metodo: "PUT", corpo });
  }, "Alterado.");
}

export async function removerMonitorado(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  if (!id) return { erro: "Monitorado inválido." };
  return executar("/canais", async () => {
    await api(`/api/agente/whatsapp/monitorados/${id}`, { metodo: "DELETE" });
  }, "Removido.");
}
