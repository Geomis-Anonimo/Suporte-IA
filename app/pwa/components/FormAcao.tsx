"use client";

import { useActionState, type ReactNode } from "react";

type Estado = { erro?: string; aviso?: string; dado?: string };

/**
 * Formulario ligado a uma Server Action: mostra a mensagem de erro (da api) ou de sucesso. {@code mostrarDado}
 * exibe um valor devolvido uma unica vez (ex.: o token pessoal recem-criado).
 */
export function FormAcao({
  acao,
  botao,
  children,
  className,
  perigo,
  mostrarDado,
}: {
  acao: (estado: Estado, form: FormData) => Promise<Estado>;
  botao: string;
  children?: ReactNode;
  className?: string;
  perigo?: boolean;
  mostrarDado?: string;
}) {
  const [estado, enviar, enviando] = useActionState(acao, {});
  return (
    <form action={enviar} className={className}>
      {children}
      <button className={perigo ? "perigo" : "principal"} disabled={enviando}>
        {enviando ? "…" : botao}
      </button>
      {estado.erro && <p className="erro" role="alert">{estado.erro}</p>}
      {estado.aviso && !estado.erro && <p className="aviso">{estado.aviso}</p>}
      {estado.dado && mostrarDado && (
        <p className="cartao">
          {mostrarDado}
          <br />
          <code className="segredo">{estado.dado}</code>
        </p>
      )}
    </form>
  );
}
