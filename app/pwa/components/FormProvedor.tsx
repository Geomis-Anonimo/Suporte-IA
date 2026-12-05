"use client";

import { useState } from "react";
import { criarProvedor } from "@/app/(app)/conexao/acoes";
import { FormAcao } from "@/components/FormAcao";

/** Novo provedor. O personalizado pede endereco (https, publico) e modelo; o OpenRouter tem endereco fixo. */
export function FormProvedor() {
  const [tipo, setTipo] = useState("OPENROUTER");
  return (
    <FormAcao acao={criarProvedor} botao="Criar provedor" className="grade">
      <label htmlFor="tipo">Tipo</label>
      <select id="tipo" name="tipo" value={tipo} onChange={(e) => setTipo(e.target.value)}>
        <option value="OPENROUTER">OpenRouter</option>
        <option value="PERSONALIZADO">Personalizado (compatível com OpenAI)</option>
      </select>
      <label htmlFor="nome">Nome</label>
      <input id="nome" name="nome" required maxLength={60} defaultValue={tipo === "OPENROUTER" ? "OpenRouter" : ""} />
      {tipo === "PERSONALIZADO" && (
        <>
          <label htmlFor="urlBase">URL base (https)</label>
          <input id="urlBase" name="urlBase" type="url" placeholder="https://api.exemplo.com/v1" required maxLength={300} />
          <label htmlFor="modelo">Modelo</label>
          <input id="modelo" name="modelo" required maxLength={200} />
          <label htmlFor="limite">Limite de chamadas por dia (opcional)</label>
          <input id="limite" name="limite" type="number" min={1} />
          <p className="aviso">
            Tudo o que você conversa (tarefas, notas, mensagens) vai para esse serviço. Use só provedores com política
            clara de retenção e que não treinem com seus dados.
          </p>
        </>
      )}
    </FormAcao>
  );
}
