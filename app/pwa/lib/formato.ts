/** Formatacao para a tela (fuso de Sao Paulo, pt-BR). */
export function dataHora(iso: string | null | undefined): string {
  if (!iso) return "—";
  return new Date(iso).toLocaleString("pt-BR", { timeZone: "America/Sao_Paulo", dateStyle: "short", timeStyle: "short" });
}

export const NOME_STATUS = { A_FAZER: "A fazer", FAZENDO: "Fazendo", BLOQUEADO: "Bloqueado", FEITO: "Feito" } as const;

/** Instante de N dias atras (ISO), para filtros como "concluidas nos ultimos 14 dias". */
export function diasAtras(dias: number): string {
  return new Date(Date.now() - dias * 24 * 60 * 60 * 1000).toISOString();
}

/** Provedores de IA: nome na tela e onde criar a chave (os nativos tem endereco fixo na api). */
export const PROVEDORES = {
  OPENROUTER: { nome: "OpenRouter", chave: "openrouter.ai/keys" },
  ANTHROPIC: { nome: "Anthropic (Claude)", chave: "console.anthropic.com" },
  OPENAI: { nome: "OpenAI (GPT)", chave: "platform.openai.com/api-keys" },
  GEMINI: { nome: "Google Gemini", chave: "aistudio.google.com/apikey" },
  PERSONALIZADO: { nome: "Personalizado (compatível com OpenAI)", chave: null },
} as const;
