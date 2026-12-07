package dev.api.agente.infra.ia;

import dev.api.agente.core.application.ErroDoProvedorException;
import dev.api.agente.core.application.SegredosDoUsuario;
import dev.api.agente.core.application.port.ModeloIA.ChamadaFerramenta;
import dev.api.agente.core.application.port.ModeloIA.Ferramenta;
import dev.api.agente.core.application.port.ModeloIA.Mensagem;
import dev.api.agente.core.application.port.ModeloIA.Resposta;
import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * O que os adaptadores de modelo (formato OpenAI e Anthropic) tem em comum: cliente HTTP protegido, nova tentativa,
 * conversao das mensagens para o Spring AI e da resposta de volta. As ferramentas vao so como definicao: executar e
 * sempre com o nosso loop.
 */
final class SpringAi {
    private SpringAi() { }

    /** 5xx e tempo esgotado tentam mais uma vez; 4xx nao. */
    static RetryTemplate novaTentativa() {
        return RetryTemplate.builder()
                .maxAttempts(2)
                .fixedBackoff(1000)
                .retryOn(FalhaTemporariaException.class)
                .retryOn(ResourceAccessException.class)
                .build();
    }

    /** Sem redirecionamento, com tempo limite e com o {@link GuardaFinal} conferindo o corpo antes de sair. */
    static RestClient.Builder http(SegredosDoUsuario segredos) {
        return RestClient.builder()
                .requestFactory(ClienteHttp.fabrica())
                .requestInterceptor(new GuardaFinal(segredos.valores()));
    }

    static List<ToolCallback> definicoes(List<Ferramenta> ferramentas) {
        return ferramentas.stream().map(SoDefinicao::new).map(ToolCallback.class::cast).toList();
    }

    /**
     * Junta todos os resultados: a Anthropic devolve texto e pedidos de ferramenta em blocos separados, e o Spring AI
     * faz um resultado por bloco (no formato da OpenAI vem um so).
     */
    static Resposta chamar(ChatModel chat, List<Mensagem> mensagens) {
        try {
            ChatResponse r = chat.call(new Prompt(paraSpringAi(mensagens)));
            if (r == null || r.getResults() == null) return new Resposta("", List.of(), 0);
            StringBuilder texto = new StringBuilder();
            List<ChamadaFerramenta> chamadas = new ArrayList<>();
            for (Generation g : r.getResults()) {
                AssistantMessage saida = g.getOutput();
                if (saida.getText() != null && !saida.getText().isBlank())
                    texto.append(texto.isEmpty() ? "" : "\n").append(saida.getText());
                saida.getToolCalls().forEach(t -> chamadas.add(new ChamadaFerramenta(t.id(), t.name(), t.arguments())));
            }
            return new Resposta(texto.toString(), chamadas, 0);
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
