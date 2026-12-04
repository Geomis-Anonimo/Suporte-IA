import Link from "next/link";
import { Chat } from "@/components/Chat";
import { api } from "@/lib/sessao";
import type { Conversa, Mensagem } from "@/lib/tipos";
import { novaConversa } from "./acoes";

/** Tela inicial: lista de conversas e o chat da conversa escolhida (?id=). */
export default async function PaginaConversa({ searchParams }: PageProps<"/conversa">) {
  const { id } = await searchParams;
  const conversas = await api<Conversa[]>("/api/agente/conversas");
  const escolhida = Number(id) > 0 ? Number(id) : conversas[0]?.id;
  const mensagens = escolhida ? await api<Mensagem[]>(`/api/agente/conversas/${escolhida}/mensagens?limite=100`) : [];

  return (
    <div className="conversa">
      <aside className="conversas">
        <form action={novaConversa}>
          <button className="principal largo">Nova conversa</button>
        </form>
        {conversas.map((c) => (
          <Link key={c.id} href={`/conversa?id=${c.id}`} aria-current={c.id === escolhida ? "true" : undefined}>
            {c.titulo ?? "Conversa nova"}
            {c.canal !== "PWA" && <span className="aviso"> · {c.canal}</span>}
          </Link>
        ))}
      </aside>
      {escolhida ? (
        <Chat key={escolhida} conversaId={escolhida} iniciais={mensagens} />
      ) : (
        <p className="aviso">Comece uma conversa nova.</p>
      )}
    </div>
  );
}
