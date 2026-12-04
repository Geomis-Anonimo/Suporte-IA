import { Menu } from "@/components/Menu";
import { api } from "@/lib/sessao";
import type { Conta } from "@/lib/tipos";

/**
 * Casca de toda tela logada. Confere a sessao na api a cada carregamento (sessao vencida ou revogada -> entrada).
 * Le cookie, entao e renderizada por requisicao e nunca cacheada entre usuarios.
 */
export default async function LayoutDoApp({ children }: LayoutProps<"/">) {
  const conta = await api<Conta>("/api/conta");
  return (
    <div className="casca">
      <Menu nome={conta.nome} admin={conta.papel === "ADMIN"} />
      <main className="conteudo">{children}</main>
    </div>
  );
}
