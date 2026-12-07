package dev.api.agente.core.domain;

/**
 * De onde vem o modelo. Os nativos tem endereco fixo (o usuario nunca escolhe para onde a chave vai) e lista de
 * modelos; so o OpenRouter informa uso e limite da chave. PERSONALIZADO: qualquer api compativel com OpenAI.
 * OpenAI e Gemini usam o formato da OpenAI (o Gemini pelo endpoint compativel oficial do Google); a Anthropic usa a
 * API Messages nativa.
 */
public enum TipoProvedor {
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1", "sk-or-"),
    ANTHROPIC("Anthropic", "https://api.anthropic.com/v1", "sk-ant-"),
    OPENAI("OpenAI", "https://api.openai.com/v1", "sk-"),
    GEMINI("Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", null),
    PERSONALIZADO("Personalizado", null, null);

    private final String rotulo;
    private final String urlFixa;
    private final String prefixoChave;

    TipoProvedor(String rotulo, String urlFixa, String prefixoChave) {
        this.rotulo = rotulo;
        this.urlFixa = urlFixa;
        this.prefixoChave = prefixoChave;
    }

    public String rotulo() {
        return rotulo;
    }

    /**
     * Se a chave tem o comeco esperado e nao e de outro provedor conhecido (ex.: "sk-ant-..." colada na OpenAI, que
     * tambem comeca com "sk-"). Sem prefixo conhecido (Gemini, personalizado), aceita.
     */
    public boolean chaveCombina(String chave) {
        if (prefixoChave == null) return true;
        if (!chave.startsWith(prefixoChave)) return false;
        for (TipoProvedor outro : values())
            if (outro != this && outro.prefixoChave != null && outro.prefixoChave.length() > prefixoChave.length()
                    && chave.startsWith(outro.prefixoChave)) return false;
        return true;
    }

    /** Endereco fixo do provedor nativo; nulo no PERSONALIZADO (o usuario informa). */
    public String urlFixa() {
        return urlFixa;
    }

    /** Comeco conhecido da chave (para avisar quando colarem a chave de outro servico); nulo = nao confere. */
    public String prefixoChave() {
        return prefixoChave;
    }

    public boolean nativo() {
        return urlFixa != null;
    }
}
