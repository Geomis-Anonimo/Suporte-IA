package dev.api.agente.infra.ia;

import dev.api.agente.core.application.SegredosDoUsuario;
import dev.api.agente.core.application.port.ModeloIA;
import dev.api.agente.core.domain.TipoProvedor;
import java.util.List;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Modelos no formato da OpenAI (OpenRouter, OpenAI, Gemini pelo endpoint compativel e o personalizado), via Spring AI.
 * Regras: a execucao automatica de ferramentas fica DESLIGADA (o loop e do nosso codigo, para o proxy e os limites
 * valerem em todo passo); a chave so vai no cabecalho; o {@link GuardaFinal} confere o corpo antes de sair.
 * So deve ser usado por dentro do {@code ModeloIAProtegido} (a config garante: este nao e um bean de ModeloIA).
 */
public class ModeloOpenAiCompativel implements ModeloIA {
    private final SegredosDoUsuario segredos;

    public ModeloOpenAiCompativel(SegredosDoUsuario segredos) {
        this.segredos = segredos;
    }

    @Override
    public Resposta responder(Conexao c, List<Mensagem> mensagens, List<Ferramenta> ferramentas, int maxTokens) {
        OpenAiApi api = OpenAiApi.builder()
                .baseUrl(c.urlBase())
                .completionsPath("/chat/completions")
                .apiKey(c.chave())
                .restClientBuilder(SpringAi.http(segredos).defaultHeader("X-Title", "Geomis Agent"))
                .webClientBuilder(WebClient.builder())
                .responseErrorHandler(new ErrosDoProvedor())
                .build();
        OpenAiChatOptions.Builder opcoes = OpenAiChatOptions.builder()
                .model(c.modelo())
                .toolCallbacks(SpringAi.definicoes(ferramentas))
                .internalToolExecutionEnabled(false);
        // a OpenAI recusa max_tokens nos modelos atuais (os de raciocinio); os demais ainda usam max_tokens
        if (c.tipo() == TipoProvedor.OPENAI) opcoes.maxCompletionTokens(maxTokens);
        else opcoes.maxTokens(maxTokens);
        OpenAiChatModel chat = OpenAiChatModel.builder()
                .openAiApi(api)
                .defaultOptions(opcoes.build())
                .retryTemplate(SpringAi.novaTentativa())
                .build();
        return SpringAi.chamar(chat, mensagens);
    }
}
