package dev.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.Papel;
import dev.api.acesso.core.domain.Usuario;
import dev.api.shared.core.port.ComoUsuarioPort;
import dev.api.shared.core.port.UsuarioAtualPort;
import jakarta.servlet.Filter;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

/** O "rodar como usuario" do bot: credencial so durante a tarefa, isolamento valendo e conta inativa barrada. */
@SpringBootTest
@ActiveProfiles("teste")
@Import(ApiDeTeste.class)
class ComoUsuarioApiTest {

    @Autowired
    WebApplicationContext contexto;
    @Autowired
    @Qualifier("springSecurityFilterChain")
    Filter seguranca;
    @Autowired
    UsuarioRepository usuarios;
    @Autowired
    ComoUsuarioPort comoUsuario;
    @Autowired
    UsuarioAtualPort usuarioAtual;

    private Usuario novo(boolean ativo) {
        String email = "bot-" + System.nanoTime() + "@exemplo.com";
        // qualquer hash serve: so precisa ter senha definida para "poder entrar"
        return usuarios.salvar(new Usuario(null, email, email, "hash", Papel.USUARIO, ativo, false, Instant.now(), null, null));
    }

    @Test
    void credencialValeSoDuranteATarefaEComoODono() throws Exception {
        Usuario u = novo(true);

        String credencial = comoUsuario.executar(u.id(), "Discord", c -> {
            assertThat(usuarioAtual.id()).isEqualTo(u.id());
            return c;
        }).orElseThrow();

        MockMvc mvc = ApiDeTeste.mvc(contexto, seguranca, credencial.substring("Bearer ".length()));
        mvc.perform(get("/api/tarefas")).andExpect(status().isUnauthorized());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void ferramentaDentroDaTarefaChamaAApiComACredencial() {
        Usuario u = novo(true);

        int codigo = comoUsuario.executar(u.id(), "Discord", c -> {
            try {
                MockMvc mvc = ApiDeTeste.mvc(contexto, seguranca, c.substring("Bearer ".length()));
                return mvc.perform(get("/api/tarefas")).andReturn().getResponse().getStatus();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }).orElseThrow();

        assertThat(codigo).isEqualTo(200);
    }

    @Test
    void contaInativaNemRoda() {
        Usuario u = novo(false);
        AtomicBoolean rodou = new AtomicBoolean();

        assertThat(comoUsuario.executar(u.id(), "Discord", c -> rodou.getAndSet(true))).isEmpty();
        assertThat(rodou).isFalse();
    }
}
