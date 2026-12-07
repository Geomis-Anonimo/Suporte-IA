package dev.api.agente.infra.ia;

import dev.api.agente.core.application.SegredosDoUsuario;
import dev.api.agente.core.application.port.ModeloIA;
import java.util.List;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.anthropic.api.AnthropicApi;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Modelos Claude pela API Messages da Anthropic ({urlBase}/messages, chave no cabecalho x-api-key), via Spring AI.
 * Mesmas regras do {@link ModeloOpenAiCompativel}: ferramentas so como definicao, cliente HTTP protegido, erros com
 * mensagem fixa. So deve ser usado por dentro do {@code ModeloIAProtegido}.
 */
public class ModeloAnthropic implements ModeloIA {
    private final SegredosDoUsuario segredos;

    public ModeloAnthropic(SegredosDoUsuario segredos) {
        this.segredos = segredos;
    }

    @Override
    public Resposta responder(Conexao c, List<Mensagem> mensagens, List<Ferramenta> ferramentas, int maxTokens) {
        AnthropicApi api = AnthropicApi.builder()
                .baseUrl(c.urlBase())
                .completionsPath("/messages")
                .apiKey(c.chave())
                .restClientBuilder(SpringAi.http(segredos))
                .webClientBuilder(WebClient.builder())
                .responseErrorHandler(new ErrosDoProvedor())
                .build();
        AnthropicChatModel chat = AnthropicChatModel.builder()
                .anthropicApi(api)
                .defaultOptions(AnthropicChatOptions.builder()
                        .model(c.modelo())
                        .maxTokens(maxTokens)
                        .toolCallbacks(SpringAi.definicoes(ferramentas))
                        .internalToolExecutionEnabled(false)
                        .build())
                .retryTemplate(SpringAi.novaTentativa())
                .build();
        return SpringAi.chamar(chat, mensagens);
    }
}
