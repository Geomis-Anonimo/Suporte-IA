import "server-only";
import { revalidatePath } from "next/cache";
import { ErroDaApi } from "@/lib/api";

/** Resultado de uma Server Action de formulario: mensagem de erro (da api) ou de sucesso. */
export type Estado = { erro?: string; aviso?: string; dado?: string };

/**
 * Roda a mutacao, atualiza a tela e devolve o erro da api como mensagem. Redirecionamentos (sessao vencida) passam
 * direto: so ErroDaApi e capturado.
 */
export async function executar(rota: string, mutacao: () => Promise<string | void>, aviso = "Pronto."): Promise<Estado> {
  try {
    const dado = await mutacao();
    revalidatePath(rota);
    return { aviso, dado: dado ?? undefined };
  } catch (e) {
    if (e instanceof ErroDaApi) return { erro: e.message };
    throw e;
  }
}

/** Texto do formulario, sem espacos nas pontas; vazio vira undefined. */
export function texto(form: FormData, campo: string): string | undefined {
  const v = form.get(campo);
  return typeof v === "string" && v.trim() ? v.trim() : undefined;
}

export function numero(form: FormData, campo: string): number | undefined {
  const v = texto(form, campo);
  return v !== undefined && /^\d+$/.test(v) ? Number(v) : undefined;
}
