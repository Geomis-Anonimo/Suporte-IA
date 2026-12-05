"use client";

import { useState } from "react";
import { criarLembrete } from "@/app/(app)/lembretes/acoes";
import { FormAcao } from "@/components/FormAcao";

/** Novo lembrete: os campos de quando mudam conforme o tipo de recorrencia. Horarios no fuso de Sao Paulo. */
export function FormLembrete() {
  const [tipo, setTipo] = useState("UNICA");
  return (
    <FormAcao acao={criarLembrete} botao="Criar lembrete" className="grade">
      <label htmlFor="titulo">Título</label>
      <input id="titulo" name="titulo" required maxLength={200} />
      <label htmlFor="mensagem">Mensagem do aviso</label>
      <textarea id="mensagem" name="mensagem" maxLength={4000} rows={3} />
      <label htmlFor="tipo">Repetição</label>
      <select id="tipo" name="tipo" value={tipo} onChange={(e) => setTipo(e.target.value)}>
        <option value="UNICA">Uma vez</option>
        <option value="DIARIA">Todo dia</option>
        <option value="SEMANAL">Toda semana</option>
        <option value="MENSAL">Todo mês</option>
      </select>
      {tipo === "UNICA" ? (
        <>
          <label htmlFor="dataHora">Data e hora</label>
          <input id="dataHora" name="dataHora" type="datetime-local" required />
        </>
      ) : (
        <>
          <label htmlFor="hora">Hora</label>
          <input id="hora" name="hora" type="time" required />
        </>
      )}
      {tipo === "SEMANAL" && (
        <select name="diaSemana" aria-label="Dia da semana" defaultValue="MONDAY">
          <option value="MONDAY">Segunda</option>
          <option value="TUESDAY">Terça</option>
          <option value="WEDNESDAY">Quarta</option>
          <option value="THURSDAY">Quinta</option>
          <option value="FRIDAY">Sexta</option>
          <option value="SATURDAY">Sábado</option>
          <option value="SUNDAY">Domingo</option>
        </select>
      )}
      {tipo === "MENSAL" && <input name="diaMes" type="number" min={1} max={31} placeholder="Dia do mês" required />}
      <label htmlFor="antecedencia">Avisar quantos minutos antes</label>
      <input id="antecedencia" name="antecedencia" type="number" min={0} max={1440} defaultValue={5} />
    </FormAcao>
  );
}
