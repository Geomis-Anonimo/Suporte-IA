import { FormAcao } from "@/components/FormAcao";
import { FormLembrete } from "@/components/FormLembrete";
import { dataHora } from "@/lib/formato";
import { api } from "@/lib/sessao";
import type { Lembrete, Recorrencia } from "@/lib/tipos";
import { excluirLembrete, testarLembrete } from "./acoes";

const DIAS: Record<string, string> = {
  MONDAY: "segunda", TUESDAY: "terça", WEDNESDAY: "quarta", THURSDAY: "quinta", FRIDAY: "sexta", SATURDAY: "sábado", SUNDAY: "domingo",
};

function descrever(r: Recorrencia): string {
  const hora = r.hora?.slice(0, 5);
  if (r.tipo === "UNICA") return `Uma vez, ${dataHora(r.dataHora ? `${r.dataHora}-03:00` : null)}`;
  if (r.tipo === "DIARIA") return `Todo dia às ${hora}`;
  if (r.tipo === "SEMANAL") return `Toda ${DIAS[r.diaSemana ?? ""] ?? r.diaSemana} às ${hora}`;
  return `Todo dia ${r.diaMes} às ${hora}`;
}

export default async function PaginaLembretes() {
  const lembretes = await api<Lembrete[]>("/api/lembretes?ativo=true");
  return (
    <section>
      <h1>Lembretes</h1>
      {lembretes.length === 0 && <p className="aviso">Nenhum lembrete ativo.</p>}
      <ul className="lista">
        {lembretes.map((l) => (
          <li key={l.id}>
            <strong>{l.titulo}</strong>
            <div className="aviso">
              {descrever(l.recorrencia)} · próximo: {dataHora(l.proximaOcorrencia)} · avisa {l.antecedenciaMin} min antes
            </div>
            {l.mensagem && (
              <details>
                <summary className="aviso">Mensagem</summary>
                <div className="markdown">{l.mensagem}</div>
              </details>
            )}
            <div className="acoes-linha">
              <FormAcao acao={testarLembrete} botao="Testar aviso">
                <input type="hidden" name="id" value={l.id} />
              </FormAcao>
              <FormAcao acao={excluirLembrete} botao="Excluir" perigo>
                <input type="hidden" name="id" value={l.id} />
              </FormAcao>
            </div>
          </li>
        ))}
      </ul>
      <h2>Novo lembrete</h2>
      <div className="cartao">
        <FormLembrete />
      </div>
    </section>
  );
}
