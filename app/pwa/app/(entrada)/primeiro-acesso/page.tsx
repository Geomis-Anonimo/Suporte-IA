import Link from "next/link";
import { FormPrimeiroAcesso } from "@/components/Formularios";

/** Primeiro acesso e "esqueci a senha": a senha e definida com um codigo recebido por e-mail. */
export default function PrimeiroAcesso() {
  return (
    <main className="entrada">
      <div className="cartao">
        <h1>Primeiro acesso</h1>
        <p className="aviso">Também serve para quem esqueceu a senha.</p>
        <FormPrimeiroAcesso />
        <p className="aviso">
          <Link href="/entrar">Voltar</Link>
        </p>
      </div>
    </main>
  );
}
