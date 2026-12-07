package dev.api.agente.infra.ia;

import dev.api.agente.core.application.SegredosDoUsuario;
import dev.api.agente.core.application.port.ModeloIA;
import dev.api.agente.core.domain.TipoProvedor;
import java.util.List;

/** Escolhe o adaptador pelo tipo do provedor: Anthropic na API Messages, o resto no formato da OpenAI. */
public class ModeloPorTipo implements ModeloIA {
    private final ModeloIA anthropic;
    private final ModeloIA formatoOpenAi;

    public ModeloPorTipo(SegredosDoUsuario segredos) {
        this(new ModeloAnthropic(segredos), new ModeloOpenAiCompativel(segredos));
    }

    ModeloPorTipo(ModeloIA anthropic, ModeloIA formatoOpenAi) {
        this.anthropic = anthropic;
        this.formatoOpenAi = formatoOpenAi;
    }

    @Override
    public Resposta responder(Conexao c, List<Mensagem> mensagens, List<Ferramenta> ferramentas, int maxTokens) {
        return (c.tipo() == TipoProvedor.ANTHROPIC ? anthropic : formatoOpenAi).responder(c, mensagens, ferramentas, maxTokens);
    }
}
