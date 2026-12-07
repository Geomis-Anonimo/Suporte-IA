package dev.api.agente.core.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.api.agente.PostgresDeTeste;
import dev.api.agente.UsuarioDeTeste;
import dev.api.agente.core.application.ProvedorService.DadosProvedor;
import dev.api.agente.core.domain.ProvedorIA;
import dev.api.agente.core.domain.TipoProvedor;
import dev.api.agente.infra.config.AgenteConfig;
import dev.api.shared.core.ConflitoException;
import dev.api.shared.core.DadosInvalidosException;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.seguranca.DetectorDeSegredos;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Provedores de IA num Postgres real: chave cifrada, isolamento por usuario e limite diario. */
@DataJpaTest(properties = "agente.chave-mestra=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({AgenteConfig.class, PostgresDeTeste.class, ProvedorServiceTest.Beans.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ProvedorServiceTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class Beans {
        @Bean
        UsuarioDeTeste usuarioDeTeste() { return new UsuarioDeTeste(); }

        @Bean
        DetectorDeSegredos detectorDeSegredos() { return new DetectorDeSegredos(); }

        @Bean
        com.fasterxml.jackson.databind.ObjectMapper objectMapper() { return new com.fasterxml.jackson.databind.ObjectMapper(); }

        @Bean
        RelogioPort relogio() {
            return new RelogioPort() {
                public Instant agora() { return Instant.parse("2026-12-06T12:00:00Z"); }

                public ZoneId fuso() { return ZoneId.of("America/Sao_Paulo"); }
            };
        }
    }

    private static final String CHAVE = "sk-or-v1-" + "a1b2".repeat(10);

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    ProvedorService provedores;
    @Autowired
    UsuarioDeTeste usuario;

    @BeforeEach
    void limpar() {
        jdbc.execute("TRUNCATE provedor_ia, agente_config, uso_ia, mascaramento RESTART IDENTITY CASCADE");
        usuario.trocarPara(1);
    }

    private ProvedorIA openRouter() {
        return provedores.criar(new DadosProvedor(TipoProvedor.OPENROUTER, "OpenRouter", null, "openai/gpt-x", null));
    }

    @Test
    void chaveFicaCifradaNoBancoESoOsQuatroFinaisAparecem() {
        ProvedorIA p = provedores.definirChave(openRouter().id(), CHAVE);

        assertThat(p.temChave()).isTrue();
        assertThat(p.chaveFinal()).isEqualTo(CHAVE.substring(CHAVE.length() - 4));
        byte[] gravado = jdbc.queryForObject("SELECT chave_cifrada FROM provedor_ia WHERE id = ?", byte[].class, p.id());
        assertThat(new String(gravado, StandardCharsets.ISO_8859_1)).doesNotContain(CHAVE).doesNotContain("sk-or-");
        assertThat(provedores.conexao(p).chave()).isEqualTo(CHAVE);
        assertThatThrownBy(() -> provedores.definirChave(p.id(), "sem-o-prefixo-certo")).isInstanceOf(DadosInvalidosException.class);
    }

    @Test
    void mudarOEnderecoApagaAChaveEEnderecoInternoERecusado() {
        assertThatThrownBy(() -> provedores.criar(new DadosProvedor(TipoProvedor.PERSONALIZADO, "Local", "https://127.0.0.1/v1", "m", null)))
                .hasMessageContaining("rede interna");
        assertThatThrownBy(() -> provedores.criar(new DadosProvedor(TipoProvedor.PERSONALIZADO, "Http", "http://8.8.8.8/v1", "m", null)))
                .hasMessageContaining("https");

        ProvedorIA p = provedores.criar(new DadosProvedor(TipoProvedor.PERSONALIZADO, "Publico", "https://8.8.8.8/v1", "m", 10));
        provedores.definirChave(p.id(), "chave-do-personalizado-123");
        ProvedorIA mesmoEndereco = provedores.atualizar(p.id(), new DadosProvedor(null, "Publico 2", null, "m2", 10));
        assertThat(mesmoEndereco.temChave()).isTrue();

        ProvedorIA outroEndereco = provedores.atualizar(p.id(), new DadosProvedor(null, null, "https://8.8.4.4/v1", "m2", 10));
        assertThat(outroEndereco.temChave()).isFalse();
        assertThat(jdbc.queryForObject("SELECT chave_cifrada IS NULL FROM provedor_ia WHERE id = ?", Boolean.class, p.id())).isTrue();
    }

    @Test
    void nomeRepetidoDaConflitoEAtivarMarcaOProvedor() {
        ProvedorIA p = openRouter();
        assertThatThrownBy(this::openRouter).isInstanceOf(ConflitoException.class);
        assertThat(provedores.ativo()).isEmpty();
        provedores.ativar(p.id());
        assertThat(provedores.ativo()).contains(p.id());
        provedores.remover(p.id());
        assertThat(provedores.ativo()).isEmpty();
    }

    @Test
    void outroUsuarioNaoVeNemUsaOProvedorDoPrimeiro() {
        ProvedorIA p = provedores.definirChave(openRouter().id(), CHAVE);
        usuario.trocarPara(2);

        assertThat(provedores.listar()).isEmpty();
        assertThatThrownBy(() -> provedores.obter(p.id())).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> provedores.definirChave(p.id(), CHAVE)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> provedores.ativar(p.id())).isInstanceOf(RecursoNaoEncontradoException.class);
        // o mesmo nome pode existir para outro usuario
        assertThat(openRouter().id()).isNotEqualTo(p.id());

        usuario.trocarPara(1);
        assertThat(provedores.listar()).extracting(ProvedorIA::id).containsExactly(p.id());
    }

    @Test
    void limiteDeChamadasPorDiaDoPersonalizado() {
        ProvedorIA p = provedores.criar(new DadosProvedor(TipoProvedor.PERSONALIZADO, "Barato", "https://8.8.8.8/v1", "m", 2));
        provedores.contarChamada(p);
        provedores.contarChamada(p);
        assertThatThrownBy(() -> provedores.contarChamada(p)).isInstanceOf(LimiteDeUsoException.class).hasMessageContaining("2 chamadas");
        assertThat(jdbc.queryForObject("SELECT chamadas FROM uso_ia WHERE provedor_id = ?", Integer.class, p.id())).isEqualTo(2);
    }

    @Test
    void nativosTemEnderecoFixoEConferemOComecoDaChave() {
        ProvedorIA claude = provedores.criar(new DadosProvedor(TipoProvedor.ANTHROPIC, "Claude", "https://outro.exemplo/v1",
                "claude-sonnet-5-5", null));
        ProvedorIA gpt = provedores.criar(new DadosProvedor(TipoProvedor.OPENAI, "GPT", null, "gpt-5", 50));
        ProvedorIA gemini = provedores.criar(new DadosProvedor(TipoProvedor.GEMINI, "Gemini", null, "gemini-2.5-flash", null));

        assertThat(List.of(claude.urlBase(), gpt.urlBase(), gemini.urlBase())).containsExactly(
                "https://api.anthropic.com/v1", "https://api.openai.com/v1",
                "https://generativelanguage.googleapis.com/v1beta/openai");
        assertThatThrownBy(() -> provedores.definirChave(gpt.id(), "sk-ant-api03-" + "x".repeat(20)))
                .hasMessageContaining("nao parece do OpenAI");
        assertThatThrownBy(() -> provedores.definirChave(claude.id(), CHAVE)).hasMessageContaining("comeca com sk-ant-");
        assertThat(provedores.definirChave(claude.id(), "sk-ant-api03-" + "x".repeat(20)).chaveFinal()).isEqualTo("xxxx");
        assertThat(provedores.definirChave(gpt.id(), "sk-proj-" + "y".repeat(20)).temChave()).isTrue();
        assertThat(provedores.definirChave(gemini.id(), "AIza" + "z".repeat(35)).temChave()).isTrue();
        assertThat(provedores.conexao(provedores.obter(claude.id())).tipo()).isEqualTo(TipoProvedor.ANTHROPIC);
    }

    @Test
    void semChaveNaoHaConexaoEPersonalizadoNaoTemListaDeModelos() {
        ProvedorIA p = openRouter();
        assertThatThrownBy(() -> provedores.conexao(p)).hasMessageContaining("sem chave");
        ProvedorIA personalizado = provedores.criar(new DadosProvedor(TipoProvedor.PERSONALIZADO, "P", "https://8.8.8.8/v1", "m", null));
        assertThatThrownBy(() -> provedores.modelos(personalizado.id())).hasMessageContaining("personalizado nao tem lista");
        assertThat(Base64.getDecoder().decode("MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")).hasSize(32);
        assertThat(List.of(p.urlBase())).containsExactly(TipoProvedor.OPENROUTER.urlFixa());
    }
}
