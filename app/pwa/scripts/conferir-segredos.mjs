// Depois do "next build": confere que nenhum valor de API_URL ou SERVICO_TOKEN foi parar nos arquivos que vao para
// o navegador (.next/static). Uso: API_URL=... SERVICO_TOKEN=... node scripts/conferir-segredos.mjs
import { readdirSync, readFileSync, statSync } from "node:fs";
import { join } from "node:path";

const segredos = [process.env.API_URL, process.env.SERVICO_TOKEN].filter((s) => s && s.length >= 8);
if (segredos.length === 0) {
  console.error("Defina API_URL e SERVICO_TOKEN (os mesmos do build) para conferir.");
  process.exit(2);
}
const arquivos = [];
(function listar(pasta) {
  for (const nome of readdirSync(pasta)) {
    const caminho = join(pasta, nome);
    if (statSync(caminho).isDirectory()) listar(caminho);
    else arquivos.push(caminho);
  }
})(".next/static");

const vazou = arquivos.filter((a) => segredos.some((s) => readFileSync(a).includes(s)));
if (vazou.length > 0) {
  console.error("Segredo encontrado em arquivos enviados ao navegador:", vazou);
  process.exit(1);
}
console.log(`OK: ${arquivos.length} arquivos de .next/static conferidos, nenhum segredo.`);
