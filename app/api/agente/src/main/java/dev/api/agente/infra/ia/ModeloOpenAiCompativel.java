package dev.api.agente.infra.ia;

import dev.api.agente.core.application.ErroDoProvedorException;
import dev.api.agente.core.application.SegredosDoUsuario;
import dev.api.agente.core.application.port.ModeloIA;
import java.util.List;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Adaptador de verdade da porta {@link ModeloIA} (OpenRouter e qualquer api compativel com OpenAI), via Spring AI.
 * Regras: a execucao automatica de ferramentas fica DESLIGADA (o loop e do nosso codigo, para o proxy e os limites
 * valerem em todo passo); a chave so vai no cabecalho; o {@link GuardaFinal} confere o corpo antes de sair; 5xx e
 * tempo esgotado tentam mais uma vez, 4xx nao.
 * So deve ser usado por dentro do {@code ModeloIAProtegido} (a config garante: este nao e um bean de ModeloIA).
 */
public class ModeloOpenAiCompativel implements ModeloIA {
    private final SegredosDoUsuario segredos;
    private final RetryTemplate novaTentativa = RetryTemplate.builder()
            .maxAttempts(2)
            .fixedBackoff(1000)
            .retryOn(FalhaTemporariaException.class)
            .retryOn(ResourceAccessException.class)
            .build();

    public ModeloOpenAiCompativel(SegredosDoUsuario segredos) {
        this.segredos = segredos;
    }

    @Override
    public Resposta responder(Conexao c, List<Mensagem> mensagens, List<Ferramenta> ferramentas, int maxTokens) {
        RestClient.Builder http = RestClient.builder()
                .requestFactory(ClienteHttp.fabrica())
                .requestInterceptor(new GuardaFinal(segredos.valores()))
                .defaultHeader("X-Title", "Geomis Agent");
        OpenAiApi api = OpenAiApi.builder()
                .baseUrl(c.urlBase())
                .completionsPath("/chat/completions")
                .apiKey(c.chave())
                .restClientBuilder(http)
                .webClientBuilder(WebClient.builder())
                .responseErrorHandler(new ErrosDoProvedor())
                .build();
        OpenAiChatModel chat = OpenAiChatModel.builder()
                .openAiApi(api)
                .defaultOptions(OpenAiChatOptions.builder()
                        .model(c.modelo())
                        .maxTokens(maxTokens)
                        .toolCallbacks(ferramentas.stream().map(SoDefinicao::new).map(ToolCallback.class::cast).toList())
                        .internalToolExecutionEnabled(false)
                        .build())
                .retryTemplate(novaTentativa)
                .build();
        try {
            ChatResponse r = chat.call(new Prompt(paraSpringAi(mensagens)));
            if (r.getResult() == null) return new Resposta("", List.of(), 0);
            AssistantMessage saida = r.getResult().getOutput();
            List<ChamadaFerramenta> chamadas = saida.getToolCalls().stream()
                    .map(t -> new ChamadaFerramenta(t.id(), t.name(), t.arguments())).toList();
            return new Resposta(saida.getText(), chamadas, 0);
        } catch (ResourceAccessException e) {
            throw new ErroDoProvedorException("O provedor de IA nao respondeu a tempo", true);
        }
    }

    private static List<Message> paraSpringAi(List<Mensagem> mensagens) {
        return mensagens.stream().<Message>map(m -> switch (m.papel()) {
            case SISTEMA -> new SystemMessage(m.texto());
            case USUARIO -> new UserMessage(m.texto());
            case ASSISTENTE -> AssistantMessage.builder()
                    .content(m.texto())
                    .toolCalls(m.chamadas().stream()
                            .map(c -> new AssistantMessage.ToolCall(c.id(), "function", c.nome(), c.argumentos())).toList())
                    .build();
            case FERRAMENTA -> ToolResponseMessage.builder()
                    .responses(List.of(new ToolResponseMessage.ToolResponse(m.idChamada(), m.nomeFerramenta(), m.texto())))
                    .build();
        }).toList();
    }

    /** So a definicao (nome, descricao, esquema) vai para o modelo; executar e com o nosso loop, nunca com o Spring AI. */
    private record SoDefinicao(Ferramenta ferramenta) implements ToolCallback {
        @Override
        public ToolDefinition getToolDefinition() {
            return ToolDefinition.builder().name(ferramenta.nome()).description(ferramenta.descricao())
                    .inputSchema(ferramenta.esquemaJson()).build();
        }

        @Override
        public String call(String argumentos) {
            throw new IllegalStateException("Ferramentas nunca sao executadas pelo Spring AI");
        }
    }
}
