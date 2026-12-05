"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { sairDaConta } from "@/app/(app)/acoes";

type Item = {
  href: "/conversa" | "/tarefas" | "/lembretes" | "/notas" | "/canais" | "/conexao" | "/perfil" | "/usuarios";
  rotulo: string;
};

/** Menu lateral no computador, barra inferior no celular (ver globals.css). */
export function Menu({ nome, admin }: { nome: string; admin: boolean }) {
  const atual = usePathname();
  const itens: Item[] = [
    { href: "/conversa", rotulo: "Conversa" },
    { href: "/tarefas", rotulo: "Tarefas" },
    { href: "/lembretes", rotulo: "Lembretes" },
    { href: "/notas", rotulo: "Notas" },
    { href: "/canais", rotulo: "Canais" },
    { href: "/conexao", rotulo: "Conexão" },
    { href: "/perfil", rotulo: "Perfil" },
    ...(admin ? [{ href: "/usuarios" as const, rotulo: "Usuários" }] : []),
  ];
  return (
    <nav className="menu" aria-label="Principal">
      <strong>Geomis · {nome}</strong>
      {itens.map((i) => (
        <Link key={i.href} href={i.href} aria-current={atual.startsWith(i.href) ? "page" : undefined}>
          {i.rotulo}
        </Link>
      ))}
      <form action={sairDaConta}>
        <button>Sair</button>
      </form>
    </nav>
  );
}
