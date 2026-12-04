package dev.api.agente.core.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.api.agente.PostgresDeTeste;
import dev.api.agente.UsuarioDeTeste;
import dev.api.agente.core.application.ProvedorService.DadosProvedor;
import dev.api.agente.core.application.port.ExecutorDeFerramentas;
import dev.api.agente.core.application.port.ModeloIA;
import dev.api.agente.core.application.port.ModeloIA.ChamadaFerramenta;
import dev.api.agente.core.application.port.ModeloIA.Papel;
import dev.api.agente.core.domain.TipoProvedor;
import dev.api.agente.infra.config.AgenteConfig;
import dev.api.shared.core.DadosInvalidosException;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.seguranca.DetectorDeSegredos;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Loop do agente num Postgres real, com modelo e ferramentas falsos (roteiro controlado pelo teste). */
@DataJpaTest(properties = "agente.chave-mestra=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({AgenteConfig.class, PostgresDeTeste.class, ConversaServiceTest.Beans.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ConversaServiceTest {

    /** Modelo de mentira: devolve as respostas do roteiro, em ordem, e guarda o que recebeu. */
    static class ModeloFalso implements ModeloIA {
        final List<Resposta> roteiro = new ArrayList<>();
        final List<List<Mensagem>> recebidos = new ArrayList<>();
        boolean sempreFerramenta;

        @Override
        public Resposta responder(Conexao conexao, List<Mensagem> mensagens, List<Ferramenta> ferramentas, int maxTokens) {
            recebidos.add(List.copyOf(mensagens));
            if (sempreFerramenta) return new Resposta("", List.of(new ChamadaFerramenta("c", "listar_squads", "{}")), 0);
            return roteiro.remove(0);
        }
    }

    static class ExecutorFalso implements ExecutorDeFerramentas {
        final List<String> credenciais = new ArrayList<>();

        @Override
        public List<ModeloIA.Ferramenta> ferramentas() { return List.of(); }

        @Override
        public Resultado executar(ChamadaFerramenta chamada, String credencial) {
            credenciais.add(credencial);
            return new Resultado(true, "{\"id\":7,\"titulo\":\"Revisar GMUD\"}", "Criou a tarefa #7: Revisar GMUD");
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Beans {
        @Bean
        UsuarioDeTeste usuarioDeTeste() { return new UsuarioDeTeste(); }

        @Bean
        DetectorDeSegredos detectorDeSegredos() { return new DetectorDeSegredos(); }

        @Bean
        ObjectMapper objectMapper() { return new ObjectMapper(); }

        @Bean
        @Primary
        ModeloFalso modeloFalso() { return new ModeloFalso(); }

        @Bean
        @Primary
        ExecutorFalso executorFalso() { return new ExecutorFalso(); }

        @Bean
        RelogioPort relogio() {
            return new RelogioPort() {
                public Instant agora() { return Instant.parse("2026-12-06T12:00:00Z"); }

                public ZoneId fuso() { return ZoneId.of("America/Sao_Paulo"); }
            };
        }
    }

    private static final String CREDENCIAL = "Bearer pat_do_usuario";

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    ConversaService conversas;
    @Autowired
    ProvedorService provedores;
    @Autowired
    ModeloFalso modelo;
    @Autowired
    ExecutorFalso executor;
    @Autowired
    UsuarioDeTeste usuario;

    @BeforeEach
    void preparar() {
        jdbc.execute("TRUNCATE provedor_ia, agente_config, uso_ia, mascaramento, conversa, mensagem RESTART IDENTITY CASCADE");
        usuario.trocarPara(1);
        modelo.roteiro.clear();
        modelo.recebidos.clear();
        modelo.sempreFerramenta = false;
        executor.credenciais.clear();
    }

    private void provedorPronto() {
        var p = provedores.criar(new DadosProvedor(TipoProvedor.PERSONALIZADO, "P", "https://8.8.8.8/v1", "modelo-x", null));
        provedores.definirChave(p.id(), "chave-do-provedor-123");
        provedores.ativar(p.id());
    }

    @Test
    void semProvedorAtivoDizOQueFalta() {
        long id = conversas.criar(null).id();
        assertThatThrownBy(() -> conversas.enviar(id, "oi", CREDENCIAL))
                .isInstanceOf(DadosInvalidosException.class).hasMessageContaining("provedor de IA ativo");
    }

    @Test
    void modeloPedeFerramentaAGenteExecutaComACredencialEDevolveOResultado() {
        provedorPronto();
        long id = conversas.criar("pwa").id();
        modelo.roteiro.add(new ModeloIA.Resposta("", List.of(
                new ChamadaFerramenta("call_1", "criar_tarefa", "{\"squadId\":1,\"titulo\":\"Revisar GMUD\"}")), 0));
        modelo.roteiro.add(new ModeloIA.Resposta("Pronto: criei a tarefa #7.", List.of(), 2));

        var r = conversas.enviar(id, "Cria uma tarefa no guardian pra revisar a GMUD", CREDENCIAL);

        assertThat(r.resposta().mensagem().texto()).isEqualTo("Pronto: criei a tarefa #7.");
        assertThat(r.acoes()).containsExactly(new ConversaService.Acao("criar_tarefa", true, "Criou a tarefa #7: Revisar GMUD"));
        assertThat(r.segredosMascarados()).isEqualTo(2);
        assertThat(executor.credenciais).containsExactly(CREDENCIAL);
        // a 2a chamada ao modelo leva o pedido e o resultado da ferramenta
        assertThat(modelo.recebidos.get(1)).extracting(ModeloIA.Mensagem::papel)
                .containsExactly(Papel.SISTEMA, Papel.USUARIO, Papel.ASSISTENTE, Papel.FERRAMENTA);
        assertThat(conversas.mensagens(id, null, null)).extracting(m -> m.mensagem().papel())
                .containsExactly(Papel.USUARIO, Papel.ASSISTENTE, Papel.FERRAMENTA, Papel.ASSISTENTE);
        assertThat(conversas.obter(id).titulo()).isEqualTo("Cria uma tarefa no guardian pra revisar a GMUD");
        // cada passo conta no limite do provedor
        assertThat(jdbc.queryForObject("SELECT chamadas FROM uso_ia", Integer.class)).isEqualTo(2);

        // a proxima mensagem leva o historico
        modelo.roteiro.add(new ModeloIA.Resposta("De nada!", List.of(), 0));
        conversas.enviar(id, "valeu", CREDENCIAL);
        assertThat(modelo.recebidos.get(2)).hasSize(6);
    }

    @Test
    void paraNoLimiteDePassos() {
        provedorPronto();
        long id = conversas.criar(null).id();
        modelo.sempreFerramenta = true;

        var r = conversas.enviar(id, "fica em loop", CREDENCIAL);

        assertThat(r.acoes()).hasSize(ConversaService.MAX_PASSOS);
        assertThat(r.resposta().mensagem().texto()).contains("limite de " + ConversaService.MAX_PASSOS + " passos");
    }

    @Test
    void outroUsuarioNaoVeNemUsaAConversa() {
        long id = conversas.criar(null).id();
        usuario.trocarPara(2);
        assertThat(conversas.listar()).isEmpty();
        assertThatThrownBy(() -> conversas.mensagens(id, null, null)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> conversas.enviar(id, "oi", CREDENCIAL)).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
