"use client";

import Link from "next/link";
import { useActionState, useSyncExternalStore } from "react";
import { confirmarCodigo, definirSenha, entrar, pedirCodigoDeSenha, type Estado } from "@/app/(entrada)/acoes";

const MODO_PWA = "(display-mode: standalone)";

/** "1" quando aberto como PWA instalada (a api da sessao mais longa so com aparelho confiavel). */
function usePwa(): string {
  return useSyncExternalStore(
    (avisar) => {
      const m = window.matchMedia(MODO_PWA);
      m.addEventListener("change", avisar);
      return () => m.removeEventListener("change", avisar);
    },
    () => (window.matchMedia(MODO_PWA).matches ? "1" : "0"),
    () => "0",
  );
}

function Mensagens({ estado }: { estado: Estado }) {
  return (
    <>
      {estado.erro && <p className="erro" role="alert">{estado.erro}</p>}
      {estado.aviso && <p className="aviso">{estado.aviso}</p>}
    </>
  );
}

export function FormEntrar({ aviso }: { aviso?: string }) {
  const [estado, acao, enviando] = useActionState(entrar, { aviso });
  const pwa = usePwa();
  return (
    <form action={acao}>
      <label htmlFor="email">E-mail</label>
      <input id="email" name="email" type="email" autoComplete="username" required maxLength={254} />
      <label htmlFor="senha">Senha</label>
      <input id="senha" name="senha" type="password" autoComplete="current-password" required maxLength={128} />
      <input type="hidden" name="pwa" value={pwa} />
      <Mensagens estado={estado} />
      <button className="principal" disabled={enviando}>{enviando ? "Entrando…" : "Entrar"}</button>
      <p className="aviso">
        <Link href="/primeiro-acesso">Primeiro acesso ou esqueci a senha</Link>
      </p>
    </form>
  );
}

export function FormCodigo() {
  const [estado, acao, enviando] = useActionState(confirmarCodigo, {});
  const pwa = usePwa();
  return (
    <form action={acao}>
      <label htmlFor="codigo">Código de 6 dígitos (enviado para o seu e-mail)</label>
      <input id="codigo" name="codigo" inputMode="numeric" autoComplete="one-time-code" pattern="\d{6}" maxLength={6} required />
      <div className="linha">
        <input id="confiar" name="confiar" type="checkbox" value="1" />
        <label htmlFor="confiar" className="em-linha">Confiar neste aparelho por 30 dias</label>
      </div>
      <input type="hidden" name="pwa" value={pwa} />
      <Mensagens estado={estado} />
      <button className="principal" disabled={enviando}>{enviando ? "Conferindo…" : "Continuar"}</button>
    </form>
  );
}

export function FormPrimeiroAcesso() {
  const [estado, acao, enviando] = useActionState(pedirCodigoDeSenha, {});
  return (
    <form action={acao}>
      <label htmlFor="email">E-mail da sua conta</label>
      <input id="email" name="email" type="email" autoComplete="username" required maxLength={254} />
      <Mensagens estado={estado} />
      <button className="principal" disabled={enviando}>{enviando ? "Enviando…" : "Enviar código"}</button>
    </form>
  );
}

export function FormDefinirSenha() {
  const [estado, acao, enviando] = useActionState(definirSenha, {
    aviso: "Se o e-mail estiver cadastrado, enviamos um código.",
  });
  return (
    <form action={acao}>
      <label htmlFor="codigo">Código de 6 dígitos</label>
      <input id="codigo" name="codigo" inputMode="numeric" autoComplete="one-time-code" pattern="\d{6}" maxLength={6} required />
      <label htmlFor="senha">Nova senha (12 caracteres ou mais; uma frase é ótima)</label>
      <input id="senha" name="senha" type="password" autoComplete="new-password" minLength={12} maxLength={128} required />
      <label htmlFor="confirmacao">Repita a nova senha</label>
      <input id="confirmacao" name="confirmacao" type="password" autoComplete="new-password" minLength={12} maxLength={128} required />
      <Mensagens estado={estado} />
      <button className="principal" disabled={enviando}>{enviando ? "Salvando…" : "Definir senha"}</button>
    </form>
  );
}
