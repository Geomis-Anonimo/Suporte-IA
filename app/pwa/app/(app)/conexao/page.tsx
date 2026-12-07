import Link from "next/link";
import { FormAcao } from "@/components/FormAcao";
import { FormProvedor } from "@/components/FormProvedor";
import { PROVEDORES } from "@/lib/formato";
import { api } from "@/lib/sessao";
import type { ModeloDisponivel, Provedor } from "@/lib/tipos";
import { ativarProvedor, definirChave, definirModelo, removerProvedor, testarProvedor } from "./acoes";

/** Provedores de IA: provedor -> chave -> modelo -> testar -> ativar. ?modelos=<id> carrega a lista do provedor nativo. */
export default async function PaginaConexao({ searchParams }: PageProps<"/conexao">) {
  const { modelos: comModelos } = await searchParams;
  const provedores = await api<Provedor[]>("/api/agente/provedores");
  const alvoModelos = provedores.find((p) => String(p.id) === comModelos && p.tipo !== "PERSONALIZADO" && p.temChave);
  const modelos = alvoModelos ? await api<ModeloDisponivel[]>(`/api/agente/provedores/${alvoModelos.id}/modelos`) : [];

  return (
    <section>
      <h1>Conexão com a IA</h1>
      <p className="aviso">
        Dica: crie uma chave de API só para o Geomis, com limite de gasto no painel do provedor. No OpenRouter, desative
        também os provedores que treinam com os seus dados. Assinaturas (Claude Pro, ChatGPT Plus) não servem aqui.
      </p>
      <ul className="lista">
        {provedores.map((p) => (
          <li key={p.id}>
            <strong>{p.nome}</strong> {p.ativo && <span className="chip">ativo</span>}
            <div className="aviso">
              {p.tipo === "PERSONALIZADO" ? `Personalizado · ${p.urlBase}` : PROVEDORES[p.tipo].nome} · modelo: {p.modelo ?? "não escolhido"} ·
              chave: {p.chave ?? "não cadastrada"}
              {p.limiteChamadasDia ? ` · limite ${p.limiteChamadasDia} chamadas/dia` : ""}
              {p.ultimoTesteOk != null && (p.ultimoTesteOk ? " · último teste ok" : " · último teste falhou")}
            </div>

            <FormAcao acao={definirChave} botao={p.temChave ? "Trocar chave" : "Guardar chave"} className="acoes-linha">
              <input type="hidden" name="id" value={p.id} />
              <input name="chave" type="password" autoComplete="off" placeholder="Cole a chave" required maxLength={500} aria-label="Chave" />
            </FormAcao>

            {p.tipo !== "PERSONALIZADO" && p.temChave && alvoModelos?.id !== p.id && (
              <p><Link href={`/conexao?modelos=${p.id}`}>Escolher modelo da lista</Link></p>
            )}
            <FormAcao acao={definirModelo} botao="Salvar modelo" className="acoes-linha">
              <input type="hidden" name="id" value={p.id} />
              <input type="hidden" name="limite" value={p.limiteChamadasDia ?? ""} />
              {alvoModelos?.id === p.id ? (
                <select name="modelo" defaultValue={p.modelo ?? ""} aria-label="Modelo">
                  {modelos.map((m) => (
                    <option key={m.id} value={m.id}>
                      {m.nome}
                      {m.entradaPorMilhaoUsd != null && ` (US$ ${m.entradaPorMilhaoUsd} / ${m.saidaPorMilhaoUsd ?? "?"} por 1M tokens)`}
                    </option>
                  ))}
                </select>
              ) : (
                <input name="modelo" defaultValue={p.modelo ?? ""} placeholder="id do modelo" maxLength={200} aria-label="Modelo" />
              )}
            </FormAcao>

            <div className="acoes-linha">
              <FormAcao acao={testarProvedor} botao="Testar">
                <input type="hidden" name="id" value={p.id} />
              </FormAcao>
              {!p.ativo && (
                <FormAcao acao={ativarProvedor} botao="Usar este">
                  <input type="hidden" name="id" value={p.id} />
                </FormAcao>
              )}
              <FormAcao acao={removerProvedor} botao="Remover" perigo>
                <input type="hidden" name="id" value={p.id} />
              </FormAcao>
            </div>
          </li>
        ))}
      </ul>

      <h2>Novo provedor</h2>
      <div className="cartao">
        <FormProvedor />
      </div>
    </section>
  );
}
