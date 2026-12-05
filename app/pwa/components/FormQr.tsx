"use client";

import { useActionState } from "react";

type Estado = { erro?: string; aviso?: string; dado?: string };

/** Botao "Conectar" do WhatsApp: mostra o QR devolvido pela api (so data URL de imagem PNG e aceita). */
export function FormQr({ acao }: { acao: (estado: Estado, form: FormData) => Promise<Estado> }) {
  const [estado, enviar, enviando] = useActionState(acao, {});
  const qr = estado.dado?.startsWith("data:image/png;base64,") ? estado.dado : undefined;
  return (
    <form action={enviar}>
      <button className="principal" disabled={enviando}>{enviando ? "…" : qr ? "Gerar outro QR" : "Conectar"}</button>
      {estado.erro && <p className="erro" role="alert">{estado.erro}</p>}
      {estado.aviso && !estado.erro && <p className="aviso">{estado.aviso}</p>}
      {/* eslint-disable-next-line @next/next/no-img-element -- QR em data URL, nao passa pelo otimizador */}
      {qr && <img className="qr" src={qr} alt="QR code para conectar o WhatsApp" width={264} height={264} />}
    </form>
  );
}
