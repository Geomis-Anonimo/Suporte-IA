import Link from "next/link";
import { FormCodigo } from "@/components/Formularios";

export default function Codigo() {
  return (
    <main className="entrada">
      <div className="cartao">
        <h1>Confirme que é você</h1>
        <FormCodigo />
        <p className="aviso">
          <Link href="/entrar">Voltar</Link>
        </p>
      </div>
    </main>
  );
}
