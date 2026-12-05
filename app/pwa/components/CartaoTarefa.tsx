"use client";

import { useState } from "react";
import { moverTarefa } from "@/app/(app)/tarefas/acoes";
import { FormAcao } from "@/components/FormAcao";
import { dataHora, NOME_STATUS } from "@/lib/formato";
import type { Status, Tarefa } from "@/lib/tipos";

/** Card do board. Mover e por seletor (funciona igual no celular); Bloqueado pede o motivo. */
export function CartaoTarefa({ tarefa }: { tarefa: Tarefa }) {
  const [destino, setDestino] = useState<Status>(tarefa.status);
  return (
    <article className={`tarefa ${tarefa.prioridade} ${tarefa.status}`}>
      <div className="titulo-tarefa">#{tarefa.id} {tarefa.titulo}</div>
      {tarefa.projetoNome && <div className="aviso">{tarefa.projetoNome}</div>}
      {tarefa.motivoBloqueio && <div className="erro">⛔ {tarefa.motivoBloqueio}</div>}
      {tarefa.concluidaEm && <div className="aviso">Concluída em {dataHora(tarefa.concluidaEm)}</div>}
      {tarefa.tags.length > 0 && (
        <div className="chips">{tarefa.tags.map((t) => <span key={t} className="chip">{t}</span>)}</div>
      )}
      {tarefa.descricao && (
        <details>
          <summary className="aviso">Descrição</summary>
          <div className="markdown">{tarefa.descricao}</div>
        </details>
      )}
      <FormAcao acao={moverTarefa} botao="Mover" className="acoes-linha">
        <input type="hidden" name="id" value={tarefa.id} />
        <select name="status" value={destino} onChange={(e) => setDestino(e.target.value as Status)} aria-label="Mover para">
          {Object.entries(NOME_STATUS).map(([valor, nome]) => (
            <option key={valor} value={valor}>{nome}</option>
          ))}
        </select>
        {destino === "BLOQUEADO" && <input name="motivo" placeholder="Motivo do bloqueio" required maxLength={500} />}
      </FormAcao>
    </article>
  );
}
