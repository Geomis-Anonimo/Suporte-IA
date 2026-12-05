import Link from "next/link";
import { notFound } from "next/navigation";
import { FormAcao } from "@/components/FormAcao";
import { ErroDaApi } from "@/lib/api";
import { dataHora } from "@/lib/formato";
import { api } from "@/lib/sessao";
import type { Nota } from "@/lib/tipos";
import { excluirNota, salvarNota } from "../acoes";

/** Uma nota: o Markdown aparece como texto (sem virar HTML) e a edicao manda a versao lida (sem sobrescrever ninguem). */
export default async function PaginaNota({ params }: PageProps<"/notas/[id]">) {
  const { id } = await params;
  if (!/^\d+$/.test(id)) notFound();
  let nota: Nota;
  try {
    nota = await api<Nota>(`/api/docs/${id}`);
  } catch (e) {
    if (e instanceof ErroDaApi && e.status === 404) notFound();
    throw e;
  }

  return (
    <section>
      <p><Link href="/notas">← Notas</Link></p>
      <h1>{nota.titulo}</h1>
      <p className="aviso">
        {nota.caminho} · versão {nota.versao} · atualizada {dataHora(nota.atualizadoEm)}
      </p>
      <div className="cartao markdown">{nota.conteudoMd}</div>

      <details className="cartao">
        <summary>Editar</summary>
        <FormAcao acao={salvarNota} botao="Salvar" className="grade">
          <input type="hidden" name="id" value={nota.id} />
          <input type="hidden" name="versao" value={nota.versao} />
          <textarea name="conteudo" defaultValue={nota.conteudoMd} rows={20} aria-label="Conteúdo" />
        </FormAcao>
        <p className="aviso">Se alguém salvou antes de você, aparece um aviso e nada é sobrescrito: recarregue a página.</p>
      </details>

      <FormAcao acao={excluirNota} botao="Mover para a lixeira" perigo className="acoes-linha">
        <input type="hidden" name="id" value={nota.id} />
      </FormAcao>
    </section>
  );
}
