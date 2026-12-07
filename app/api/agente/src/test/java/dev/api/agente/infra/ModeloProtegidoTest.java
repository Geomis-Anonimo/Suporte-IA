package dev.api.agente.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import dev.api.agente.core.application.ErroDoProvedorException;
import dev.api.agente.core.application.ModeloIAProtegido;
import dev.api.agente.core.application.SegredoNoEnvioException;
import dev.api.agente.core.application.SegredosDoUsuario;
import dev.api.agente.core.application.port.ModeloIA;
import dev.api.agente.core.application.port.ModeloIA.Conexao;
import dev.api.agente.core.application.port.ModeloIA.Mensagem;
import dev.api.agente.core.application.port.ModeloIA.Papel;
import dev.api.agente.core.application.port.UsoRepository;
import dev.api.agente.core.application.protecao.ProtecaoDeSaida;
import dev.api.agente.core.domain.TipoProvedor;
import dev.api.agente.infra.ia.ModeloOpenAiCompativel;
import dev.api.shared.core.seguranca.DetectorDeSegredos;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Proxy de saida de ponta a ponta contra um servidor falso no formato da OpenAI: o corpo que sai so tem marcadores,
 * a resposta volta restaurada, a guarda final barra o que escapar e os erros do provedor viram mensagens fixas.
 */
class ModeloProtegidoTest {
    private static final String CHAVE_DO_PROVEDOR = "sk-or-v1-" + "f".repeat(40);
    private static final String OUTRA_CHAVE = "chave-de-outro-" + "provedor-999";

    private HttpServer servidor;
    private final List<String> corpos = new ArrayList<>();
    private final AtomicInteger chamadas = new AtomicInteger();
    private volatile int status = 200;
    private volatile String conteudo = "ok";
    private volatile boolean pedirFerramenta;
    private final List<String> mascarados = new ArrayList<>();

    private final SegredosDoUsuario segredos = new SegredosDoUsuario(null, null, null) {
        @Override
        public List<String> valores() { return List.of(CHAVE_DO_PROVEDOR, OUTRA_CHAVE); }
    };
    private final UsoRepository uso = new UsoRepository() {
        public int chamadas(long provedorId, LocalDate dia) { return 0; }

        public void registrarChamada(long provedorId, LocalDate dia) { }

        public void registrarMascaramento(String tipo, int quantidade) { mascarados.add(tipo + "=" + quantidade); }
    };

    @BeforeEach
    void subir() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/v1/chat/completions", troca -> {
            chamadas.incrementAndGet();
            corpos.add(new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String mensagem = pedirFerramenta
                    ? "{\"role\":\"assistant\",\"content\":null,\"tool_calls\":[{\"id\":\"call_1\",\"type\":\"function\","
                    + "\"function\":{\"name\":\"criar_tarefa\",\"arguments\":\"{\\\"squadId\\\":1,\\\"titulo\\\":\\\"Revisar GMUD\\\"}\"}}]}"
                    : "{\"role\":\"assistant\",\"content\":\"" + conteudo + "\"}";
            byte[] resposta = status == 200
                    ? ("{\"id\":\"x\",\"object\":\"chat.completion\",\"created\":1,\"model\":\"m\",\"choices\":[{\"index\":0,"
                    + "\"message\":" + mensagem + ",\"finish_reason\":\"" + (pedirFerramenta ? "tool_calls" : "stop") + "\"}],"
                    + "\"usage\":{\"prompt_tokens\":1,\"completion_tokens\":1,\"total_tokens\":2}}").getBytes(StandardCharsets.UTF_8)
                    : "{\"error\":{\"message\":\"detalhe interno do provedor\"}}".getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(status, resposta.length);
            troca.getResponseBody().write(resposta);
            troca.close();
        });
        servidor.start();
    }

    @AfterEach
    void descer() {
        servidor.stop(0);
    }

    private Conexao conexao() {
        return new Conexao(1, TipoProvedor.PERSONALIZADO, "http://127.0.0.1:" + servidor.getAddress().getPort() + "/v1", CHAVE_DO_PROVEDOR, "modelo-x");
    }

    private ModeloIA protegido() {
        return new ModeloIAProtegido(new ModeloOpenAiCompativel(segredos), new ProtecaoDeSaida(new DetectorDeSegredos()), segredos, uso);
    }

    @Test
    void oQueSaiSoTemMarcadoresEARespostaVoltaRestaurada() {
        conteudo = "Guardei a [[SEGREDO_CREDENCIAL_1]] e o cpf [[SEGREDO_CPF_1]].";
        String cpf = "529.982.247-25";
        String github = "ghp_" + "z9".repeat(18);

        var r = protegido().responder(conexao(), List.of(
                new Mensagem(Papel.SISTEMA, "Voce e o Geomis."),
                new Mensagem(Papel.USUARIO, "Anota: " + OUTRA_CHAVE + ", cpf " + cpf + " e token " + github)), List.of(), 50);

        assertThat(corpos).hasSize(1);
        assertThat(corpos.get(0)).doesNotContain(OUTRA_CHAVE, CHAVE_DO_PROVEDOR, cpf, github)
                .contains("[[SEGREDO_CREDENCIAL_1]]", "[[SEGREDO_CPF_1]]", "[[SEGREDO_TOKEN_GITHUB_1]]");
        assertThat(r.texto()).isEqualTo("Guardei a " + OUTRA_CHAVE + " e o cpf " + cpf + ".");
        assertThat(r.segredosMascarados()).isEqualTo(3);
        assertThat(mascarados).contains("CREDENCIAL=1", "CPF=1", "TOKEN_GITHUB=1");
    }

    @Test
    void guardaFinalBarraSegredoSeAlguemPularOProxy() {
        ModeloIA semProxy = new ModeloOpenAiCompativel(segredos);
        assertThatThrownBy(() -> semProxy.responder(conexao(), List.of(new Mensagem(Papel.USUARIO, "vaza " + OUTRA_CHAVE)),
                List.of(), 50)).isInstanceOf(SegredoNoEnvioException.class);
        assertThat(chamadas.get()).isZero();
    }

    @Test
    void ferramentasVaoComoDefinicaoEPedidoEResultadoFazemOCiclo() {
        var ferramenta = new ModeloIA.Ferramenta("criar_tarefa", "Cria tarefa", """
                {"type":"object","properties":{"titulo":{"type":"string"}}}""");
        pedirFerramenta = true;
        var r = protegido().responder(conexao(), List.of(new Mensagem(Papel.USUARIO, "cria uma tarefa")), List.of(ferramenta), 50);

        assertThat(corpos.get(0)).contains("\"tools\"", "\"criar_tarefa\"");
        assertThat(r.chamadas()).singleElement().satisfies(c -> {
            assertThat(c.id()).isEqualTo("call_1");
            assertThat(c.nome()).isEqualTo("criar_tarefa");
            assertThat(c.argumentos()).contains("Revisar GMUD");
        });

        pedirFerramenta = false;
        conteudo = "Criei a tarefa.";
        var fim = protegido().responder(conexao(), List.of(
                new Mensagem(Papel.USUARIO, "cria uma tarefa"),
                Mensagem.pedido("", r.chamadas()),
                Mensagem.resultado("call_1", "criar_tarefa", "{\"id\":42,\"token\":\"" + OUTRA_CHAVE + "\"}")),
                List.of(ferramenta), 50);

        assertThat(corpos.get(1)).contains("\"tool_call_id\":\"call_1\"", "\"role\":\"tool\"")
                .doesNotContain(OUTRA_CHAVE);
        assertThat(fim.texto()).isEqualTo("Criei a tarefa.");
        assertThat(fim.chamadas()).isEmpty();
    }

    @Test
    void errosDoProvedorViramMensagensFixasEFalhaTemporariaTentaDeNovoUmaVez() {
        status = 401;
        assertThatThrownBy(() -> protegido().responder(conexao(), List.of(new Mensagem(Papel.USUARIO, "oi")), List.of(), 10))
                .isInstanceOf(ErroDoProvedorException.class).hasMessage("Chave invalida ou sem permissao no provedor");
        assertThat(chamadas.get()).isEqualTo(1);

        status = 503;
        chamadas.set(0);
        assertThatThrownBy(() -> protegido().responder(conexao(), List.of(new Mensagem(Papel.USUARIO, "oi")), List.of(), 10))
                .isInstanceOf(ErroDoProvedorException.class).hasMessageNotContaining("detalhe interno");
        assertThat(chamadas.get()).isEqualTo(2);
    }

    @Test
    void conexaoNuncaMostraAChave() {
        assertThat(conexao().toString()).doesNotContain(CHAVE_DO_PROVEDOR).contains("****");
    }
}
