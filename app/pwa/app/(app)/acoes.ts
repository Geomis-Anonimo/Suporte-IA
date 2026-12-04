"use server";

import { redirect } from "next/navigation";
import { chamarApi } from "@/lib/api";
import { apagarSessao, lerSessao, origem } from "@/lib/sessao";

/** "Sair": encerra a sessao na api e apaga o cookie (mesmo se a api ja tiver vencido a sessao). */
export async function sairDaConta() {
  const sessao = await lerSessao();
  if (sessao) {
    try {
      await chamarApi("/api/acesso/sair", { metodo: "POST", sessao, ...(await origem()) });
    } catch {
      // sessao ja vencida: so apagar o cookie
    }
  }
  await apagarSessao();
  redirect("/entrar");
}
