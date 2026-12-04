"use server";

import { redirect } from "next/navigation";
import { z } from "zod";
import { chamarApi, ErroDaApi } from "@/lib/api";
import { gravarDesafio, gravarSessao, lerAparelho, lerDesafio, origem } from "@/lib/sessao";
import type { LoginResposta } from "@/lib/tipos";

/**
 * Acoes das telas de entrada. A regra (senha, codigo, escada de espera) e toda da api; aqui so se valida o formato,
 * repassa e guarda os tokens em cookies HttpOnly. Mensagens de erro vem da api (sempre genericas no login).
 */

export type Estado = { erro?: string; aviso?: string };

const EMAIL = z.string().trim().email().max(254);
const SENHA = z.string().min(1).max(128);
const CODIGO = z.string().trim().regex(/^\d{6}$/, "O codigo tem 6 digitos.");

function erro(e: unknown): Estado {
  if (e instanceof ErroDaApi) return { erro: e.message };
  return { erro: "Nao foi possivel concluir agora. Tente de novo em instantes." };
}

export async function entrar(_: Estado, form: FormData): Promise<Estado> {
  const dados = z.object({ email: EMAIL, senha: SENHA, pwa: z.string().optional() }).safeParse({
    email: form.get("email"),
    senha: form.get("senha"),
    pwa: form.get("pwa") ?? undefined,
  });
  if (!dados.success) return { erro: "Informe e-mail e senha." };
  let r: LoginResposta;
  try {
    r = await chamarApi<LoginResposta>("/api/acesso/login", {
      metodo: "POST",
      corpo: { email: dados.data.email, senha: dados.data.senha, aparelho: await lerAparelho(), pwa: dados.data.pwa === "1" },
      ...(await origem()),
    });
  } catch (e) {
    return erro(e);
  }
  if (r.resultado === "ENTROU" && r.sessao) {
    await gravarSessao(r.sessao);
    redirect("/conversa");
  }
  if (!r.desafio) return { erro: "Nao foi possivel concluir agora. Tente de novo em instantes." };
  await gravarDesafio(r.desafio);
  redirect("/entrar/codigo");
}

export async function confirmarCodigo(_: Estado, form: FormData): Promise<Estado> {
  const codigo = CODIGO.safeParse(form.get("codigo"));
  if (!codigo.success) return { erro: "O codigo tem 6 digitos." };
  const desafio = await lerDesafio();
  if (!desafio) return { erro: "O codigo venceu. Volte e entre de novo." };
  let r: LoginResposta;
  try {
    r = await chamarApi<LoginResposta>("/api/acesso/codigo", {
      metodo: "POST",
      corpo: { desafio, codigo: codigo.data, confiarAparelho: form.get("confiar") === "1", pwa: form.get("pwa") === "1" },
      ...(await origem()),
    });
  } catch (e) {
    return erro(e);
  }
  if (!r.sessao) return { erro: "Nao foi possivel concluir agora. Tente de novo em instantes." };
  await gravarSessao(r.sessao, r.aparelho);
  redirect("/conversa");
}

/** Sempre a mesma resposta, exista ou nao o e-mail. */
export async function pedirCodigoDeSenha(_: Estado, form: FormData): Promise<Estado> {
  const email = EMAIL.safeParse(form.get("email"));
  if (!email.success) return { erro: "Informe um e-mail valido." };
  let desafio: string;
  try {
    desafio = (await chamarApi<{ desafio: string }>("/api/acesso/primeiro-acesso", {
      metodo: "POST",
      corpo: { email: email.data },
      ...(await origem()),
    })).desafio;
  } catch (e) {
    return erro(e);
  }
  await gravarDesafio(desafio);
  redirect("/primeiro-acesso/senha");
}

export async function definirSenha(_: Estado, form: FormData): Promise<Estado> {
  const dados = z
    .object({ codigo: CODIGO, senha: z.string().min(12, "A senha precisa de 12 caracteres ou mais.").max(128), confirmacao: z.string() })
    .safeParse({ codigo: form.get("codigo"), senha: form.get("senha"), confirmacao: form.get("confirmacao") });
  if (!dados.success) return { erro: dados.error.issues[0]?.message ?? "Dados invalidos." };
  if (dados.data.senha !== dados.data.confirmacao) return { erro: "As senhas nao conferem." };
  const desafio = await lerDesafio();
  if (!desafio) return { erro: "O codigo venceu. Peca outro." };
  try {
    await chamarApi("/api/acesso/definir-senha", {
      metodo: "POST",
      corpo: { desafio, codigo: dados.data.codigo, novaSenha: dados.data.senha },
      ...(await origem()),
    });
  } catch (e) {
    return erro(e);
  }
  redirect("/entrar?senha=definida");
}
