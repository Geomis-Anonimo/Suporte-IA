import { notFound } from "next/navigation";
import { FormAcao } from "@/components/FormAcao";
import { ErroDaApi } from "@/lib/api";
import { dataHora } from "@/lib/formato";
import { api } from "@/lib/sessao";
import type { Conta, IpBloqueado, Usuario } from "@/lib/tipos";
import { alterarUsuario, bloquearIp, criarUsuario, encerrarSessoes, liberarIp, zerarEscada } from "./acoes";

/** Administracao: usuarios e IPs bloqueados. So para ADMIN (a api tambem recusa os demais). */
export default async function PaginaUsuarios() {
  const conta = await api<Conta>("/api/conta");
  if (conta.papel !== "ADMIN") notFound();
  let usuarios: Usuario[];
  let ips: IpBloqueado[];
  try {
    [usuarios, ips] = await Promise.all([
      api<Usuario[]>("/api/admin/usuarios"),
      api<IpBloqueado[]>("/api/admin/ips-bloqueados"),
    ]);
  } catch (e) {
    // 403: entrou com token pessoal; administrar exige login com senha
    if (e instanceof ErroDaApi && e.status === 403) {
      return <section><h1>Usuários</h1><p className="erro">Para administrar, entre com e-mail e senha.</p></section>;
    }
    throw e;
  }

  return (
    <section>
      <h1>Usuários</h1>
      <ul className="lista">
        {usuarios.map((u) => (
          <li key={u.id}>
            <strong>{u.nome}</strong> · {u.email} {u.papel === "ADMIN" && <span className="chip">admin</span>}
            {!u.ativo && <span className="chip">inativo</span>}
            {u.excluidoEm && <span className="chip">excluído</span>}
            <div className="aviso">
              {u.senhaDefinida ? "senha definida" : "ainda sem senha"} · último acesso{" "}
              {u.ultimoAcessoEm ? dataHora(u.ultimoAcessoEm) : "nunca"}            </div>
            {u.id !== conta.id && !u.excluidoEm && (
              <div className="acoes-linha">
                <FormAcao acao={alterarUsuario} botao={u.ativo ? "Desativar" : "Ativar"} perigo={u.ativo}>
                  <input type="hidden" name="id" value={u.id} />
                  <input type="hidden" name="ativo" value={String(!u.ativo)} />
                </FormAcao>
                <FormAcao acao={zerarEscada} botao="Zerar tentativas">
                  <input type="hidden" name="id" value={u.id} />
                </FormAcao>
                <FormAcao acao={encerrarSessoes} botao="Encerrar sessões" perigo>
                  <input type="hidden" name="id" value={u.id} />
                </FormAcao>
              </div>
            )}
          </li>
        ))}
      </ul>

      <h2>Novo usuário</h2>
      <div className="cartao">
        <FormAcao acao={criarUsuario} botao="Criar usuário" className="grade">
          <label htmlFor="nome">Nome</label>
          <input id="nome" name="nome" required maxLength={100} />
          <label htmlFor="email">E-mail</label>
          <input id="email" name="email" type="email" required maxLength={200} />
          <label htmlFor="papel">Papel</label>
          <select id="papel" name="papel" defaultValue="USUARIO">
            <option value="USUARIO">Usuário</option>
            <option value="ADMIN">Administrador</option>
          </select>
        </FormAcao>
      </div>

      <h2>IPs bloqueados</h2>
      {ips.length === 0 && <p className="aviso">Nenhum.</p>}
      <ul className="lista">
        {ips.map((b) => (
          <li key={b.ip}>
            <code>{b.ip}</code> · {b.motivo} · {dataHora(b.bloqueadoEm)}
            <FormAcao acao={liberarIp} botao="Liberar">
              <input type="hidden" name="ip" value={b.ip} />
            </FormAcao>
          </li>
        ))}
      </ul>
      <div className="cartao">
        <FormAcao acao={bloquearIp} botao="Bloquear IP" className="grade" perigo>
          <label htmlFor="ip">IP</label>
          <input id="ip" name="ip" required maxLength={45} />
          <label htmlFor="motivo">Motivo</label>
          <input id="motivo" name="motivo" maxLength={200} />
        </FormAcao>
      </div>
    </section>
  );
}
