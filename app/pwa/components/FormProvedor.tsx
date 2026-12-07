"use client";

import { useState } from "react";
import { criarProvedor } from "@/app/(app)/conexao/acoes";
import { FormAcao } from "@/components/FormAcao";
import { PROVEDORES } from "@/lib/formato";
import type { TipoProvedor } from "@/lib/tipos";

/**
 * Novo provedor. Os nativos (OpenRouter, Anthropic, OpenAI, Gemini) tem endereco fixo e lista de modelos; o
 * personalizado pede endereco (https, publico) e modelo.
 */
export function FormProvedor() {
  const [tipo, setTipo] = useState<TipoProvedor>("OPENROUTER");
  const personalizado = tipo === "PERSONALIZADO";
  return (
    <FormAcao acao={criarProvedor} botao="Criar provedor" className="grade">
      <label htmlFor="tipo">Tipo</label>
      <select id="tipo" name="tipo" value={tipo} onChange={(e) => setTipo(e.target.value as TipoProvedor)}>
        {(Object.keys(PROVEDORES) as TipoProvedor[]).map((t) => (
          <option key={t} value={t}>{PROVEDORES[t].nome}</option>
        ))}
      </select>
      <label htmlFor="nome">Nome</label>
      <input id="nome" key={tipo} name="nome" required maxLength={60} defaultValue={personalizado ? "" : PROVEDORES[tipo].nome} />
      {personalizado && (
        <>
          <label htmlFor="urlBase">URL base (https)</label>
          <input id="urlBase" name="urlBase" type="url" placeholder="https://api.exemplo.com/v1" required maxLength={300} />
          <label htmlFor="modelo">Modelo</label>
          <input id="modelo" name="modelo" required maxLength={200} />
        </>
      )}
      {tipo !== "OPENROUTER" && (
        <>
          <label htmlFor="limite">Limite de chamadas por dia (opcional)</label>
          <input id="limite" name="limite" type="number" min={1} />
        </>
      )}
      <p className="aviso">
        {PROVEDORES[tipo].chave
          ? `Use uma chave de API criada em ${PROVEDORES[tipo].chave}, só para o Geomis e com limite de gasto. Assinaturas (Claude Pro, ChatGPT Plus, Gemini Advanced) não servem aqui.`
          : "Tudo o que você conversa (tarefas, notas, mensagens) vai para esse serviço. Use só provedores com política clara de retenção e que não treinem com seus dados."}
      </p>
    </FormAcao>
  );
}
