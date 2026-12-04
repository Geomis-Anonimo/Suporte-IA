import { FormEntrar } from "@/components/Formularios";

/** Login (sem "cadastre-se": contas so sao criadas pelo admin). */
export default async function Entrar({ searchParams }: PageProps<"/entrar">) {
  const { senha, motivo } = await searchParams;
  const aviso =
    senha === "definida" ? "Senha definida. Agora é só entrar." : motivo === "expirou" ? "Sua sessão expirou. Entre de novo." : undefined;
  return (
    <main className="entrada">
      <div className="cartao">
        <h1>Geomis</h1>
        <FormEntrar aviso={aviso} />
      </div>
    </main>
  );
}
