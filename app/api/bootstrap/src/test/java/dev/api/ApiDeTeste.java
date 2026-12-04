package dev.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import dev.api.acesso.core.application.CredencialService;
import dev.api.acesso.core.application.port.EmailPort;
import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.Papel;
import dev.api.acesso.core.domain.Usuario;
import jakarta.servlet.Filter;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Apoio aos testes da aplicacao inteira: Postgres real, e-mail falso e chamadas HTTP como o BFF faria
 * (token de servico + Bearer de um usuario). Cada classe de teste usa um usuario proprio: os dados nao se misturam.
 */
@TestConfiguration(proxyBeanMethods = false)
@Import(PostgresDeTeste.class)
public class ApiDeTeste {
    public static final String SERVICO = "token-de-servico-so-para-os-testes-0123456789";

    /** Guarda os e-mails em vez de enviar. */
    public static class EmailDeTeste implements EmailPort {
        public final List<String> textos = new ArrayList<>();

        @Override
        public void enviar(String para, String assunto, String texto) { textos.add(texto); }
    }

    @Bean
    @Primary
    EmailDeTeste emailDeTeste() { return new EmailDeTeste(); }

    /** Cria um usuario ativo e devolve um token pessoal dele. */
    public static String tokenDeNovoUsuario(UsuarioRepository usuarios, CredencialService credenciais, String email, Papel papel) {
        Usuario u = usuarios.salvar(new Usuario(null, email, email, null, papel, true, false, Instant.now(), null, null));
        return credenciais.criarToken(u.id(), "teste", 1).valor();
    }

    /** MockMvc com a seguranca de verdade; toda requisicao leva o token de servico e, se informado, o Bearer. */
    public static MockMvc mvc(WebApplicationContext contexto, Filter seguranca, String bearer) {
        var padrao = get("/").header("X-Servico-Token", SERVICO);
        if (bearer != null) padrao.header("Authorization", "Bearer " + bearer);
        return MockMvcBuilders.webAppContextSetup(contexto).addFilters(seguranca).defaultRequest(padrao).build();
    }
}
