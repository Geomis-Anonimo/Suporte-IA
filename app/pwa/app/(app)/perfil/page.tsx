import { FormAcao } from "@/components/FormAcao";
import { dataHora } from "@/lib/formato";
import { api } from "@/lib/sessao";
import type { Aparelho, Conta, Sessao, TokenPessoal } from "@/lib/tipos";
import { criarToken, encerrarSessao, esquecerAparelho, excluirConta, revogarToken, trocarSenha } from "./acoes";

/** Dados da conta, senha, sessoes abertas, aparelhos confiaveis, tokens pessoais e exclusao da conta. */
export default async function PaginaPerfil() {
  const [conta, sessoes, aparelhos, tokens] = await Promise.all([
    api<Conta>("/api/conta"),
    api<Sessao[]>("/api/conta/sessoes"),
    api<Aparelho[]>("/api/conta/aparelhos"),
    api<TokenPessoal[]>("/api/conta/tokens"),
  ]);
  const tokensAtivos = tokens.filter((t) => !t.revogadoEm);

  return (
    <section>
      <h1>Perfil</h1>
      <p>
        <strong>{conta.nome}</strong> · {conta.email} · {conta.papel === "ADMIN" ? "administrador" : "usuário"}
      </p>

      <h2>Trocar senha</h2>
      <div className="cartao">
        <FormAcao acao={trocarSenha} botao="Trocar senha" className="grade">
          <label htmlFor="senhaAtual">Senha atual</label>
          <input id="senhaAtual" name="senhaAtual" type="password" autoComplete="current-password" required />
          <label htmlFor="novaSenha">Nova senha (12 caracteres ou mais)</label>
          <input id="novaSenha" name="novaSenha" type="password" autoComplete="new-password" minLength={12} maxLength={128} required />
          <label htmlFor="confirmacao">Repita a nova senha</label>
          <input id="confirmacao" name="confirmacao" type="password" autoComplete="new-password" required />
          <p className="aviso">Ao trocar, todas as sessões, aparelhos confiáveis e tokens são encerrados.</p>
        </FormAcao>
      </div>

      <h2>Sessões abertas</h2>
      <ul className="lista">
        {sessoes.map((s) => (
          <li key={s.id}>
            {s.userAgent ?? "Aparelho desconhecido"}
            <div className="aviso">
              IP {s.ip ?? "?"} · último uso {dataHora(s.ultimoUsoEm)} · vence {dataHora(s.expiraEm)}
            </div>
            <FormAcao acao={encerrarSessao} botao="Encerrar" perigo>
              <input type="hidden" name="id" value={s.id} />
            </FormAcao>
          </li>
        ))}
      </ul>

      <h2>Aparelhos confiáveis</h2>
      {aparelhos.length === 0 && <p className="aviso">Nenhum: todo login pede o código do e-mail.</p>}
      <ul className="lista">
        {aparelhos.map((a) => (
          <li key={a.id}>
            {a.nome ?? "Aparelho"}
            <div className="aviso">desde {dataHora(a.criadoEm)} · vence {dataHora(a.expiraEm)}</div>
            <FormAcao acao={esquecerAparelho} botao="Esquecer" perigo>
              <input type="hidden" name="id" value={a.id} />
            </FormAcao>
          </li>
        ))}
      </ul>

      <h2>Tokens pessoais</h2>
      <p className="aviso">Para ferramentas como o Claude Code acessarem a sua conta. Não dão acesso à administração.</p>
      <ul className="lista">
        {tokensAtivos.map((t) => (
          <li key={t.id}>
            <strong>{t.nome}</strong> <code>{t.prefixo}…</code>
            <div className="aviso">
              criado {dataHora(t.criadoEm)} · vence {dataHora(t.expiraEm)} · último uso{" "}
              {t.ultimoUsoEm ? dataHora(t.ultimoUsoEm) : "nunca"}
            </div>
            <FormAcao acao={revogarToken} botao="Revogar" perigo>
              <input type="hidden" name="id" value={t.id} />
            </FormAcao>
          </li>
        ))}
      </ul>
      <div className="cartao">
        <FormAcao acao={criarToken} botao="Criar token" className="grade"
          mostrarDado="Copie agora: este valor não aparece de novo.">
          <label htmlFor="nomeToken">Nome</label>
          <input id="nomeToken" name="nome" required maxLength={60} placeholder="ex.: Claude Code no notebook" />
          <label htmlFor="dias">Validade (dias, até 90)</label>
          <input id="dias" name="dias" type="number" min={1} max={90} defaultValue={90} required />
          <label htmlFor="senhaToken">Senha atual</label>
          <input id="senhaToken" name="senhaAtual" type="password" autoComplete="current-password" required />
        </FormAcao>
      </div>

      <h2>Excluir conta</h2>
      <details className="cartao">
        <summary>Quero excluir minha conta</summary>
        <FormAcao acao={excluirConta} botao="Excluir conta" className="grade" perigo>
          <p className="aviso">A conta para de entrar. Os dados ficam guardados (exclusão lógica), não são apagados.</p>
          <label htmlFor="senhaExcluir">Senha atual</label>
          <input id="senhaExcluir" name="senhaAtual" type="password" autoComplete="current-password" required />
          <label htmlFor="confirmo">Digite EXCLUIR</label>
          <input id="confirmo" name="confirmo" required autoComplete="off" />
        </FormAcao>
      </details>
    </section>
  );
}
