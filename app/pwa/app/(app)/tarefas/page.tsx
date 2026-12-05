import Link from "next/link";
import { CartaoTarefa } from "@/components/CartaoTarefa";
import { FormAcao } from "@/components/FormAcao";
import { diasAtras, NOME_STATUS } from "@/lib/formato";
import { api } from "@/lib/sessao";
import type { Squad, Status, Tarefa } from "@/lib/tipos";
import { criarSquad, criarTarefa } from "./acoes";

const COLUNAS: Status[] = ["A_FAZER", "FAZENDO", "BLOQUEADO", "FEITO"];

/** Board de tarefas do squad escolhido (?squad=). Feito mostra so os ultimos 14 dias. */
export default async function PaginaTarefas({ searchParams }: PageProps<"/tarefas">) {
  const { squad } = await searchParams;
  const squads = await api<Squad[]>("/api/squads");
  const escolhido = squads.find((s) => String(s.id) === squad) ?? squads[0];
  const desde = diasAtras(14);
  const tarefas = escolhido
    ? await api<Tarefa[]>(`/api/tarefas?squadId=${escolhido.id}&concluidasDesde=${encodeURIComponent(desde)}`)
    : [];

  return (
    <section>
      <h1>Tarefas</h1>
      <nav className="abas" aria-label="Squads">
        {squads.map((s) => (
          <Link key={s.id} href={`/tarefas?squad=${s.id}`} aria-current={s.id === escolhido?.id ? "page" : undefined}>
            {s.nome}
          </Link>
        ))}
      </nav>

      {escolhido ? (
        <div className="board">
          {COLUNAS.map((coluna) => (
            <div key={coluna} className="coluna">
              <h2>{NOME_STATUS[coluna]} ({tarefas.filter((t) => t.status === coluna).length})</h2>
              {coluna === "A_FAZER" && (
                <FormAcao acao={criarTarefa} botao="Adicionar" className="grade">
                  <input type="hidden" name="squadId" value={escolhido.id} />
                  <input name="titulo" placeholder="+ Nova tarefa" required maxLength={200} aria-label="Título da tarefa" />
                  <select name="prioridade" defaultValue="MEDIA" aria-label="Prioridade">
                    <option value="ALTA">Alta</option>
                    <option value="MEDIA">Média</option>
                    <option value="BAIXA">Baixa</option>
                  </select>
                </FormAcao>
              )}
              {tarefas.filter((t) => t.status === coluna).map((t) => <CartaoTarefa key={t.id} tarefa={t} />)}
            </div>
          ))}
        </div>
      ) : (
        <p className="aviso">Nenhum squad ainda. Crie o primeiro abaixo.</p>
      )}

      <details className="cartao">
        <summary>Novo squad</summary>
        <FormAcao acao={criarSquad} botao="Criar squad" className="grade">
          <label htmlFor="slug">Slug (ex.: guardian)</label>
          <input id="slug" name="slug" required maxLength={60} />
          <label htmlFor="nome">Nome</label>
          <input id="nome" name="nome" required maxLength={100} />
        </FormAcao>
      </details>
    </section>
  );
}
