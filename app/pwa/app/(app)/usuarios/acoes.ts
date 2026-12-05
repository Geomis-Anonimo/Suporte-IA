"use server";

import { z } from "zod";
import { executar, numero, texto, type Estado } from "@/lib/acao";
import { api } from "@/lib/sessao";

/** Administracao. Quem decide se pode e a api (papel ADMIN e login com senha); aqui so se valida o formato. */

export async function criarUsuario(_: Estado, form: FormData): Promise<Estado> {
  const dados = z
    .object({ nome: z.string().min(1).max(100), email: z.email().max(200), papel: z.enum(["ADMIN", "USUARIO"]) })
    .safeParse({ nome: texto(form, "nome"), email: texto(form, "email"), papel: texto(form, "papel") });
  if (!dados.success) return { erro: "Informe nome, e-mail válido e papel." };
  return executar("/usuarios", async () => {
    await api("/api/admin/usuarios", { metodo: "POST", corpo: dados.data });
  }, "Usuário criado. Ele recebe um e-mail para definir a senha.");
}

/** Ativa/desativa a conta (os outros campos ficam como estao). */
export async function alterarUsuario(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  if (!id) return { erro: "Usuário inválido." };
  return executar("/usuarios", async () => {
    await api(`/api/admin/usuarios/${id}`, { metodo: "PUT", corpo: { ativo: texto(form, "ativo") === "true" } });
  }, "Alterado.");
}

export async function zerarEscada(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  if (!id) return { erro: "Usuário inválido." };
  return executar("/usuarios", async () => {
    await api(`/api/admin/usuarios/${id}/zerar-escada`, { metodo: "POST" });
  }, "Tentativas zeradas: ele pode entrar de novo.");
}

export async function encerrarSessoes(_: Estado, form: FormData): Promise<Estado> {
  const id = numero(form, "id");
  if (!id) return { erro: "Usuário inválido." };
  return executar("/usuarios", async () => {
    await api(`/api/admin/usuarios/${id}/encerrar-sessoes`, { metodo: "POST" });
  }, "Sessões encerradas.");
}

export async function bloquearIp(_: Estado, form: FormData): Promise<Estado> {
  const ip = texto(form, "ip");
  if (!ip || !z.union([z.ipv4(), z.ipv6()]).safeParse(ip).success) return { erro: "IP inválido." };
  return executar("/usuarios", async () => {
    await api("/api/admin/ips-bloqueados", { metodo: "POST", corpo: { ip, motivo: texto(form, "motivo")?.slice(0, 200) } });
  }, "IP bloqueado.");
}

export async function liberarIp(_: Estado, form: FormData): Promise<Estado> {
  const ip = texto(form, "ip");
  if (!ip || !z.union([z.ipv4(), z.ipv6()]).safeParse(ip).success) return { erro: "IP inválido." };
  return executar("/usuarios", async () => {
    await api(`/api/admin/ips-bloqueados/${encodeURIComponent(ip)}`, { metodo: "DELETE" });
  }, "IP liberado.");
}
