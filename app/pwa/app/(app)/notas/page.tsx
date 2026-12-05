import Link from "next/link";
import { FormAcao } from "@/components/FormAcao";
import { api } from "@/lib/sessao";
import type { ArvoreSquad, ResumoNota } from "@/lib/tipos";
import { criarNota } from "./acoes";

function ItemNota({ n }: { n: ResumoNota }) {
  return (
    <li>
      <Link href={`/notas/${n.id}`}>{n.titulo}</Link>
      <div className="aviso">{n.caminho}</div>
      {/* o trecho vem da busca, com os termos entre ** (mostrado como texto, sem HTML) */}
      {n.trecho && <div className="aviso">{n.trecho}</div>}
    </li>
  );
}

/** Busca (?q=, sem acento, por relevancia) ou, sem busca, a arvore time -> projeto -> notas. */
export default async function PaginaNotas({ searchParams }: PageProps<"/notas">) {
  const { q } = await searchParams;
  const busca = typeof q === "string" ? q.trim().slice(0, 200) : "";
  const resultados = busca ? await api<ResumoNota[]>(`/api/docs?busca=${encodeURIComponent(busca)}&limite=30`) : [];
  const arvore = busca ? [] : await api<ArvoreSquad[]>("/api/docs/arvore");

  return (
    <section>
      <h1>Notas</h1>
      <form className="envio" action="/notas" role="search">
        <input name="q" defaultValue={busca} placeholder="Buscar nas notas (sem acento funciona)" maxLength={200} aria-label="Buscar" />
        <button className="principal">Buscar</button>
      </form>

      {busca ? (
        <>
          <h2>{resultados.length} resultado(s)</h2>
          <ul className="lista">{resultados.map((n) => <ItemNota key={n.id} n={n} />)}</ul>
        </>
      ) : (
        arvore.map((s) => (
          <details key={s.squad ?? "raiz"} className="cartao">
            <summary>{s.squad ?? "Raiz"}</summary>
            <ul className="lista">{s.notas.map((n) => <ItemNota key={n.id} n={n} />)}</ul>
            {s.projetos.map((p) => (
              <details key={p.projeto}>
                <summary>{p.projeto} ({p.notas.length})</summary>
                <ul className="lista">{p.notas.map((n) => <ItemNota key={n.id} n={n} />)}</ul>
              </details>
            ))}
          </details>
        ))
      )}

      <h2>Nova nota</h2>
      <div className="cartao">
        <FormAcao acao={criarNota} botao="Criar nota" className="grade">
          <label htmlFor="caminho">Caminho (ex.: guardian/projects/x/reunioes/2026-12-05-assunto.md)</label>
          <input id="caminho" name="caminho" required maxLength={300} />
          <label htmlFor="conteudo">Conteúdo (Markdown; o título é a primeira linha com &quot;# &quot;)</label>
          <textarea id="conteudo" name="conteudo" rows={8} />
        </FormAcao>
      </div>
    </section>
  );
}
