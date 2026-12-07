package dev.api.agente.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.api.agente.core.application.SegredosDoUsuario;
import dev.api.agente.core.application.port.CatalogoDeModelos.ModeloDisponivel;
import dev.api.agente.core.application.port.ModeloIA;
import dev.api.agente.core.application.port.ModeloIA.ChamadaFerramenta;
import dev.api.agente.core.application.port.ModeloIA.Conexao;
import dev.api.agente.core.application.port.ModeloIA.Mensagem;
import dev.api.agente.core.application.port.ModeloIA.Papel;
import dev.api.agente.core.domain.TipoProvedor;
import dev.api.agente.infra.ia.CatalogoDeModelosHttp;
import dev.api.agente.infra.ia.ModeloPorTipo;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Provedores nativos contra um servidor falso: a Anthropic vai pela API Messages (x-api-key, tool_use/tool_result),
 * a OpenAI recebe max_completion_tokens, e a lista de modelos de cada um fica so com modelos de conversa.
 */
class ProvedoresNativosTest {
    private static final String CHAVE_ANTHROPIC = "sk-ant-api03-" + "a".repeat(30);
    private static final String CHAVE_OPENAI = "sk-proj-" + "b".repeat(30);

    private HttpServer servidor;
    private final Map<String, String> corpos = new ConcurrentHashMap<>();
    private final Map<String, String> chaves = new ConcurrentHashMap<>();

    private final SegredosDoUsuario segredos = new SegredosDoUsuario(null, null, null) {
        @Override
        public List<String> valores() { return List.of(CHAVE_ANTHROPIC, CHAVE_OPENAI); }
    };

    @BeforeEach
    void subir() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/v1/messages", t -> responder(t, "messages", """
                {"id":"msg_1","type":"message","role":"assistant","model":"claude-x",
                 "content":[{"type":"text","text":"Vou criar."},
                            {"type":"tool_use","id":"toolu_1","name":"criar_tarefa","input":{"titulo":"Revisar"}}],
                 "stop_reason":"tool_use","stop_sequence":null,"usage":{"input_tokens":1,"output_tokens":1}}"""));
        servidor.createContext("/v1/chat/completions", t -> responder(t, "completions", """
                {"id":"x","object":"chat.completion","created":1,"model":"m","choices":[{"index":0,
                 "message":{"role":"assistant","content":"ok"},"finish_reason":"stop"}],
                 "usage":{"prompt_tokens":1,"completion_tokens":1,"total_tokens":2}}"""));
        servidor.createContext("/v1/models", t -> responder(t, "models", t.getRequestHeaders().containsKey("x-api-key")
                ? """
                {"data":[{"id":"claude-sonnet-5-5","display_name":"Claude Sonnet 5.5","type":"model"},
                         {"id":"claude-haiku-5-5","display_name":"","type":"model"}],"has_more":false}"""
                : """
                {"object":"list","data":[{"id":"gpt-5"},{"id":"o4-mini"},{"id":"whisper-1"},{"id":"gpt-4o-realtime-preview"},
                 {"id":"text-embedding-3-small"},{"id":"models/gemini-2.5-flash"},{"id":"models/text-embedding-004"},
                 {"id":"models/gemini-2.5-flash-preview-tts"}]}"""));
        servidor.start();
    }

    private void responder(HttpExchange t, String nome, String json) throws IOException {
        corpos.put(nome, new String(t.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        String chave = t.getRequestHeaders().getFirst("x-api-key");
        chaves.put(nome, chave != null ? "x-api-key " + chave : String.valueOf(t.getRequestHeaders().getFirst("Authorization")));
        byte[] resposta = json.getBytes(StandardCharsets.UTF_8);
        t.getResponseHeaders().add("Content-Type", "application/json");
        t.sendResponseHeaders(200, resposta.length);
        t.getResponseBody().write(resposta);
        t.close();
    }

    @AfterEach
    void descer() {
        servidor.stop(0);
    }

    private Conexao conexao(TipoProvedor tipo, String chave, String modelo) {
        return new Conexao(1, tipo, "http://127.0.0.1:" + servidor.getAddress().getPort() + "/v1", chave, modelo);
    }

    @Test
    void anthropicPelaApiMessagesComFerramentasNosDoisSentidos() {
        var ferramenta = new ModeloIA.Ferramenta("criar_tarefa", "Cria tarefa", """
                {"type":"object","properties":{"titulo":{"type":"string"}}}""");
        var historico = List.of(
                new Mensagem(Papel.SISTEMA, "Voce e o Geomis."),
                new Mensagem(Papel.USUARIO, "lista minhas tarefas"),
                Mensagem.pedido("", List.of(new ChamadaFerramenta("toolu_0", "listar_tarefas", "{}"))),
                Mensagem.resultado("toolu_0", "listar_tarefas", "[]"),
                new Mensagem(Papel.USUARIO, "cria uma"));

        var r = new ModeloPorTipo(segredos).responder(conexao(TipoProvedor.ANTHROPIC, CHAVE_ANTHROPIC, "claude-x"),
                historico, List.of(ferramenta), 300);

        assertThat(chaves.get("messages")).isEqualTo("x-api-key " + CHAVE_ANTHROPIC);
        assertThat(corpos.get("messages")).contains("\"system\"", "Voce e o Geomis.", "\"criar_tarefa\"", "\"tool_use\"",
                "\"tool_result\"", "toolu_0", "\"max_tokens\":300").doesNotContain(CHAVE_ANTHROPIC);
        assertThat(corpos).doesNotContainKey("completions");
        assertThat(r.texto()).isEqualTo("Vou criar.");
        assertThat(r.chamadas()).singleElement().satisfies(c -> {
            assertThat(c.id()).isEqualTo("toolu_1");
            assertThat(c.nome()).isEqualTo("criar_tarefa");
            assertThat(c.argumentos()).contains("Revisar");
        });
    }

    @Test
    void openAiRecebeMaxCompletionTokensEOsOutrosMaxTokens() {
        var modelo = new ModeloPorTipo(segredos);
        var pergunta = List.of(new Mensagem(Papel.USUARIO, "oi"));

        assertThat(modelo.responder(conexao(TipoProvedor.OPENAI, CHAVE_OPENAI, "gpt-5"), pergunta, List.of(), 40).texto())
                .isEqualTo("ok");
        assertThat(corpos.get("completions")).contains("\"max_completion_tokens\":40").doesNotContain("\"max_tokens\"");
        assertThat(chaves.get("completions")).isEqualTo("Bearer " + CHAVE_OPENAI);

        modelo.responder(conexao(TipoProvedor.GEMINI, CHAVE_OPENAI, "gemini-2.5-flash"), pergunta, List.of(), 40);
        assertThat(corpos.get("completions")).contains("\"max_tokens\":40").doesNotContain("max_completion_tokens");
    }

    @Test
    void listaDeModelosFicaSoComModelosDeConversa() {
        var catalogo = new CatalogoDeModelosHttp(segredos);

        assertThat(catalogo.modelos(conexao(TipoProvedor.ANTHROPIC, CHAVE_ANTHROPIC, null)))
                .extracting(ModeloDisponivel::id, ModeloDisponivel::nome)
                .containsExactlyInAnyOrder(tuple("claude-haiku-5-5", "claude-haiku-5-5"),
                        tuple("claude-sonnet-5-5", "Claude Sonnet 5.5"));
        assertThat(chaves.get("models")).isEqualTo("x-api-key " + CHAVE_ANTHROPIC);

        assertThat(catalogo.modelos(conexao(TipoProvedor.OPENAI, CHAVE_OPENAI, null))).extracting(ModeloDisponivel::id)
                .containsExactly("gpt-5", "o4-mini");
        assertThat(chaves.get("models")).isEqualTo("Bearer " + CHAVE_OPENAI);
        assertThat(catalogo.modelos(conexao(TipoProvedor.GEMINI, CHAVE_OPENAI, null))).extracting(ModeloDisponivel::id)
                .containsExactly("gemini-2.5-flash");
    }
}
