import Link from "next/link";
import { FormDefinirSenha } from "@/components/Formularios";

export default function DefinirSenha() {
  return (
    <main className="entrada">
      <div className="cartao">
        <h1>Defina sua senha</h1>
        <FormDefinirSenha />
        <p className="aviso">
          <Link href="/primeiro-acesso">Pedir outro código</Link>
        </p>
      </div>
    </main>
  );
}
