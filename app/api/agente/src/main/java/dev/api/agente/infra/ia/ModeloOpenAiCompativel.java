package dev.api.agente.infra.ia;

import dev.api.agente.core.application.ErroDoProvedorException;
import dev.api.agente.core.application.SegredosDoUsuario;
import dev.api.agente.core.application.port.ModeloIA;
import java.util.List;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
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
    public Resposta responder(Conexao c, List<Mensagem> mensagens, int maxTokens) {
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
                        .internalToolExecutionEnabled(false)
                        .build())
                .retryTemplate(novaTentativa)
                .build();
        try {
            ChatResponse r = chat.call(new Prompt(paraSpringAi(mensagens)));
            String texto = r.getResult() == null ? null : r.getResult().getOutput().getText();
            return new Resposta(texto == null ? "" : texto, 0);
        } catch (ResourceAccessException e) {
            throw new ErroDoProvedorException("O provedor de IA nao respondeu a tempo", true);
        }
    }

    private static List<Message> paraSpringAi(List<Mensagem> mensagens) {
        return mensagens.stream().<Message>map(m -> switch (m.papel()) {
            case SISTEMA -> new SystemMessage(m.texto());
            case USUARIO -> new UserMessage(m.texto());
            case ASSISTENTE -> new AssistantMessage(m.texto());
        }).toList();
    }
}
