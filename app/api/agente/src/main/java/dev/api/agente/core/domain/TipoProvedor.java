package dev.api.agente.core.domain;

/** OPENROUTER: endereco fixo, lista de modelos e consulta de uso. PERSONALIZADO: qualquer api compativel com OpenAI. */
public enum TipoProvedor {
    OPENROUTER, PERSONALIZADO;

    public static final String URL_OPENROUTER = "https://openrouter.ai/api/v1";
}
