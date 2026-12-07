-- Provedores nativos alem do OpenRouter: Anthropic, OpenAI e Gemini (endereco fixo, definido no codigo).
ALTER TABLE provedor_ia DROP CONSTRAINT provedor_ia_tipo_check;
ALTER TABLE provedor_ia ADD CONSTRAINT provedor_ia_tipo_check
  CHECK (tipo IN ('OPENROUTER', 'ANTHROPIC', 'OPENAI', 'GEMINI', 'PERSONALIZADO'));
