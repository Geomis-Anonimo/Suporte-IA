import Link from "next/link";
import { FormAcao } from "@/components/FormAcao";
import { FormQr } from "@/components/FormQr";
import { ErroDaApi } from "@/lib/api";
import { api } from "@/lib/sessao";
import type { GrupoWhatsapp, Monitorado, SituacaoWhatsapp } from "@/lib/tipos";
import {
  alterarMonitorado, conectarWhatsapp, definirGrupoGeomis, desconectarWhatsapp, monitorar, removerMonitorado, salvarPalavras,
} from "./acoes";

const NOME_ESTADO = { CONECTADO: "conectado", AGUARDANDO_QR: "aguardando a leitura do QR", DESCONECTADO: "desconectado" };

function SeletorDeGrupo({ grupos, nome, padrao }: { grupos: GrupoWhatsapp[]; nome: string; padrao?: string | null }) {
  const escolhido = grupos.find((g) => g.jid === padrao);
  return (
    <select name={nome} defaultValue={escolhido ? `${escolhido.jid}|${escolhido.nome}` : ""} aria-label="Grupo" required>
      <option value="" disabled>Escolha um grupo</option>
      {grupos.map((g) => <option key={g.jid} value={`${g.jid}|${g.nome}`}>{g.nome}</option>)}
    </select>
  );
}

/** Servico do WhatsApp fora do ar ou desligado (502/503 da api) vira aviso na tela; o resto continua sendo erro. */
async function seDisponivel<T>(chamada: Promise<T>): Promise<T | null> {
  try {
    return await chamada;
  } catch (e) {
    if (e instanceof ErroDaApi && (e.status === 502 || e.status === 503)) return null;
    throw e;
  }
}

/** WhatsApp (Evolution): conexao, grupo do Geomis, palavras-chave e o que monitorar. Discord fica no Perfil. */
export default async function PaginaCanais() {
  const situacao = await seDisponivel(api<SituacaoWhatsapp>("/api/agente/whatsapp"));
  if (!situacao) {
    return (
      <section>
        <h1>Canais</h1>
        <p className="aviso">O Discord (conversa e avisos por DM) fica em <Link href="/perfil">Perfil</Link>.</p>
        <h2>WhatsApp</h2>
        <div className="cartao">
          <p>
            O serviço do WhatsApp está fora do ar ou desligado. Para ligar, na pasta do projeto:{" "}
            <code>docker compose --profile whatsapp up -d</code>
          </p>
        </div>
      </section>
    );
  }
  const conectado = situacao.estado === "CONECTADO";
  const [grupos, monitorados] = await Promise.all([
    conectado ? seDisponivel(api<GrupoWhatsapp[]>("/api/agente/whatsapp/grupos")).then((g) => g ?? []) : Promise.resolve([]),
    api<Monitorado[]>("/api/agente/whatsapp/monitorados"),
  ]);
  const livres = grupos.filter((g) => g.jid !== situacao.grupoGeomisJid && !monitorados.some((m) => m.jid === g.jid));

  return (
    <section>
      <h1>Canais</h1>
      <p className="aviso">O Discord (conversa e avisos por DM) fica em <Link href="/perfil">Perfil</Link>.</p>

      <h2>WhatsApp</h2>
      <div className="cartao">
        <p>Situação: <strong>{NOME_ESTADO[situacao.estado]}</strong></p>
        {conectado ? (
          <FormAcao acao={desconectarWhatsapp} botao="Desconectar" perigo />
        ) : (
          <>
            <p className="aviso">
              O Geomis entra como um aparelho conectado do seu WhatsApp. Ele não marca nada como lido, não baixa o
              histórico e só lê os chats que você escolher abaixo; o texto das mensagens não é guardado.
            </p>
            <FormQr acao={conectarWhatsapp} />
          </>
        )}
      </div>

      {conectado && (
        <>
          <h2>Grupo do Geomis</h2>
          <div className="cartao">
            <p className="aviso">
              Crie no WhatsApp um grupo só seu (pode ser só com você) e escolha aqui. O que você escrever lá vira um pedido
              ao Geomis; as respostas, os lembretes e os alertas chegam lá com o prefixo [geomis]. Mensagens de outras
              pessoas nesse grupo são ignoradas.
            </p>
            {situacao.grupoGeomisNome && <p>Atual: <strong>{situacao.grupoGeomisNome}</strong></p>}
            <FormAcao acao={definirGrupoGeomis} botao="Usar este grupo" className="acoes-linha">
              <SeletorDeGrupo grupos={grupos} nome="grupo" padrao={situacao.grupoGeomisJid} />
            </FormAcao>
          </div>
        </>
      )}

      <h2>Monitorados</h2>
      <p className="aviso">
        Nada é monitorado até você escolher. Em &quot;importantes&quot;, só mensagens com as palavras-chave geram alerta; em
        &quot;todas&quot;, qualquer mensagem.
      </p>
      {monitorados.length === 0 && <p className="aviso">Nenhum chat monitorado.</p>}
      <ul className="lista">
        {monitorados.map((m) => (
          <li key={m.id}>
            <strong>{m.nome}</strong> {!m.ativo && <span className="chip">pausado</span>}
            <div className="aviso">{m.tipo === "GRUPO" ? "grupo" : "contato"} · {m.modo === "TODAS" ? "todas" : "importantes"}</div>
            <div className="acoes-linha">
              <FormAcao acao={alterarMonitorado} botao={m.ativo ? "Pausar" : "Retomar"}>
                <input type="hidden" name="id" value={m.id} />
                <input type="hidden" name="ativo" value={String(!m.ativo)} />
              </FormAcao>
              <FormAcao acao={alterarMonitorado} botao={m.modo === "TODAS" ? "Só importantes" : "Todas"}>
                <input type="hidden" name="id" value={m.id} />
                <input type="hidden" name="modo" value={m.modo === "TODAS" ? "IMPORTANTES" : "TODAS"} />
              </FormAcao>
              <FormAcao acao={removerMonitorado} botao="Remover" perigo>
                <input type="hidden" name="id" value={m.id} />
              </FormAcao>
            </div>
          </li>
        ))}
      </ul>
      {conectado && livres.length > 0 && (
        <div className="cartao">
          <FormAcao acao={monitorar} botao="Monitorar" className="grade">
            <SeletorDeGrupo grupos={livres} nome="grupo" />
            <select name="modo" defaultValue="IMPORTANTES" aria-label="Modo">
              <option value="IMPORTANTES">Só importantes</option>
              <option value="TODAS">Todas as mensagens</option>
            </select>
          </FormAcao>
        </div>
      )}

      <h2>Palavras-chave</h2>
      <div className="cartao">
        <FormAcao acao={salvarPalavras} botao="Salvar" className="grade">
          <label htmlFor="palavras">Separadas por vírgula (sem diferença de acento ou maiúscula)</label>
          <textarea id="palavras" name="palavras" rows={3} maxLength={1000} defaultValue={situacao.palavrasChave} />
        </FormAcao>
      </div>
    </section>
  );
}
