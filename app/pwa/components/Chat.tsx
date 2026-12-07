"use client";

import { useEffect, useRef, useState, useTransition } from "react";
import { enviarMensagem } from "@/app/(app)/conversa/acoes";
import type { Acao, Mensagem } from "@/lib/tipos";

type Item = { id: string; papel: "USUARIO" | "ASSISTENTE"; texto: string; acoes?: Acao[]; mascarados?: number };

/** So o que a pessoa le: mensagens dela e respostas finais (pedidos e resultados de ferramenta ficam de fora). */
function paraItens(mensagens: Mensagem[]): Item[] {
  return mensagens
    .filter((m) => m.papel === "USUARIO" || (m.papel === "ASSISTENTE" && m.ferramentas.length === 0))
    .map((m) => ({ id: String(m.id), papel: m.papel as Item["papel"], texto: m.texto }));
}

/**
 * Chat. O texto e mostrado como texto puro (white-space: pre-wrap): nada vindo do modelo vira HTML.
 * Enter envia; Shift+Enter quebra linha.
 */
export function Chat({ conversaId, iniciais }: { conversaId: number; iniciais: Mensagem[] }) {
  const [itens, setItens] = useState<Item[]>(() => paraItens(iniciais));
  const [texto, setTexto] = useState("");
  const [erro, setErro] = useState<string>();
  const [pensando, iniciar] = useTransition();
  const fim = useRef<HTMLDivElement>(null);

  // Com chaves: o efeito nao pode devolver nada. scrollIntoView devolve uma Promise nos navegadores novos, e o
  // React chamaria esse retorno como "limpeza" ao sair da tela (erro "h is not a function").
  useEffect(() => {
    fim.current?.scrollIntoView({ block: "end" });
  }, [itens, pensando]);

  function enviar() {
    const t = texto.trim();
    if (!t || pensando) return;
    setErro(undefined);
    setTexto("");
    setItens((atual) => [...atual, { id: `local-${Date.now()}`, papel: "USUARIO", texto: t }]);
    iniciar(async () => {
      const r = await enviarMensagem(conversaId, t);
      if (!r.ok) {
        setErro(r.erro);
        return;
      }
      setItens((atual) => [
        ...atual,
        {
          id: String(r.resposta.mensagem.id),
          papel: "ASSISTENTE",
          texto: r.resposta.mensagem.texto,
          acoes: r.resposta.acoes,
          mascarados: r.resposta.segredosMascarados,
        },
      ]);
    });
  }

  return (
    <section className="chat" aria-label="Conversa">
      <div className="mensagens" aria-live="polite">
        {itens.map((i) => (
          <div key={i.id} className={`balao ${i.papel === "USUARIO" ? "usuario" : "assistente"}`}>
            {i.texto}
            {i.acoes && i.acoes.length > 0 && (
              <details className="acoes">
                <summary>{i.acoes.length} ação(ões)</summary>
                <ul>
                  {i.acoes.map((a, n) => (
                    <li key={n}>{a.ok ? "✓" : "✗"} {a.resumo}</li>
                  ))}
                </ul>
              </details>
            )}
            {!!i.mascarados && <div className="acoes">🛡 {i.mascarados} segredo(s) mascarado(s) antes de ir para a IA</div>}
          </div>
        ))}
        {pensando && <div className="balao assistente aviso">pensando…</div>}
        <div ref={fim} />
      </div>
      {erro && <p className="erro" role="alert">{erro}</p>}
      <form
        className="envio"
        onSubmit={(e) => {
          e.preventDefault();
          enviar();
        }}
      >
        <textarea
          value={texto}
          onChange={(e) => setTexto(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter" && !e.shiftKey) {
              e.preventDefault();
              enviar();
            }
          }}
          placeholder="Escreva para o Geomis…"
          maxLength={8000}
          aria-label="Mensagem"
        />
        <button className="principal" disabled={pensando || !texto.trim()}>Enviar</button>
      </form>
    </section>
  );
}
