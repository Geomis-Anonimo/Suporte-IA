import type { Metadata, Viewport } from "next";
import { connection } from "next/server";
import { RegistrarServiceWorker } from "@/components/RegistrarServiceWorker";
import "./globals.css";

export const metadata: Metadata = {
  title: "Geomis",
  description: "Assistente pessoal",
  applicationName: "Geomis",
  appleWebApp: { capable: true, title: "Geomis", statusBarStyle: "default" },
  icons: { apple: "/apple-touch-icon.png" },
  robots: { index: false, follow: false },
};

export const viewport: Viewport = {
  themeColor: "#1f2a44",
  width: "device-width",
  initialScale: 1,
};

/**
 * Toda pagina e renderizada por requisicao (connection): o CSP usa um nonce novo a cada requisicao, e pagina
 * estatica nao recebe nonce (os scripts dela seriam bloqueados).
 */
export default async function RootLayout({ children }: LayoutProps<"/">) {
  await connection();
  return (
    <html lang="pt-BR">
      <body>
        {children}
        <RegistrarServiceWorker />
      </body>
    </html>
  );
}
