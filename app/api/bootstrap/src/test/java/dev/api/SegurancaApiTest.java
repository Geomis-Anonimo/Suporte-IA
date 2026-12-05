package dev.api;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.api.acesso.core.application.CredencialService;
import dev.api.acesso.core.application.port.CodificadorDeSenha;
import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.Papel;
import dev.api.acesso.core.domain.Usuario;
import jakarta.servlet.Filter;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Regras de seguranca HTTP da api inteira (como o BFF chama em producao). */
@SpringBootTest
@ActiveProfiles("teste")
@Import(ApiDeTeste.class)
class SegurancaApiTest {

    @Autowired
    WebApplicationContext contexto;
    @Autowired
    @Qualifier("springSecurityFilterChain")
    Filter seguranca;
    @Autowired
    UsuarioRepository usuarios;
    @Autowired
    CredencialService credenciais;
    @Autowired
    CodificadorDeSenha senhas;
    @Autowired
    ObjectMapper json;

    private MockMvc semNada() {
        return MockMvcBuilders.webAppContextSetup(contexto).addFilters(seguranca).build();
    }

    private String token(Papel papel) {
        return ApiDeTeste.tokenDeNovoUsuario(usuarios, credenciais, "seg-" + System.nanoTime() + "@exemplo.com", papel);
    }

    @Test
    void semTokenDeServicoNadaResponde() throws Exception {
        semNada().perform(get("/api/tarefas")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("Nao autorizado"));
        semNada().perform(post("/api/acesso/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.com\",\"senha\":\"x\"}"))
                .andExpect(status().isUnauthorized());
        semNada().perform(get("/api/tarefas").header("X-Servico-Token", "token-errado-com-o-mesmo-tamanho-0123456789"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void comTokenDeServicoMasSemCredencialSoOLoginResponde() throws Exception {
        MockMvc mvc = ApiDeTeste.mvc(contexto, seguranca, null);
        mvc.perform(get("/api/tarefas")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.erro").value("Nao autenticado"));
        mvc.perform(get("/api/docs/arvore")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/tarefas").header("Authorization", "Bearer sessao-inventada")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/acesso/primeiro-acesso").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ninguem@exemplo.com\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.mensagem").value("Se o e-mail estiver cadastrado, enviamos um codigo."));
    }

    /** Webhook do WhatsApp: sem BFF e sem usuario, mas so com o segredo dele; nao abre nenhuma outra rota. */
    @Test
    void webhookDoWhatsappSoComOSegredo() throws Exception {
        String evento = "{\"event\":\"connection.update\",\"instance\":\"geomis-1\",\"data\":{}}";
        semNada().perform(post("/api/entrada/whatsapp").contentType(MediaType.APPLICATION_JSON).content(evento))
                .andExpect(status().isUnauthorized());
        semNada().perform(post("/api/entrada/whatsapp").contentType(MediaType.APPLICATION_JSON).content(evento)
                        .header("X-Webhook-Segredo", "segredo-errado-com-o-mesmo-tamanho-de-antes-0123456"))
                .andExpect(status().isUnauthorized());
        semNada().perform(post("/api/entrada/whatsapp").contentType(MediaType.APPLICATION_JSON).content(evento)
                        .header("X-Webhook-Segredo", "segredo-do-webhook-so-para-os-testes-0123456789"))
                .andExpect(status().isOk());
        // o segredo do webhook nao vale como login em lugar nenhum
        semNada().perform(get("/api/agente/whatsapp").header("X-Webhook-Segredo", "segredo-do-webhook-so-para-os-testes-0123456789"))
                .andExpect(status().isUnauthorized());
        ApiDeTeste.mvc(contexto, seguranca, null).perform(get("/api/agente/whatsapp/monitorados"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminSoComSessaoDeLoginENuncaComTokenPessoal() throws Exception {
        String tokenAdmin = token(Papel.ADMIN);
        ApiDeTeste.mvc(contexto, seguranca, tokenAdmin).perform(get("/api/admin/usuarios")).andExpect(status().isForbidden());
        ApiDeTeste.mvc(contexto, seguranca, token(Papel.USUARIO)).perform(get("/api/admin/usuarios")).andExpect(status().isForbidden());

        Usuario admin = usuarios.salvar(new Usuario(null, "Admin 2", "adm-" + System.nanoTime() + "@exemplo.com",
                senhas.codificar("frase longa do admin dois"), Papel.ADMIN, true, false, Instant.now(), null, null));
        String sessao = credenciais.criarSessao(admin, false, "127.0.0.1", "teste").token();
        ApiDeTeste.mvc(contexto, seguranca, sessao).perform(get("/api/admin/usuarios")).andExpect(status().isOk());
        // criar token pessoal tambem so com sessao de login
        ApiDeTeste.mvc(contexto, seguranca, tokenAdmin).perform(post("/api/conta/tokens").contentType(MediaType.APPLICATION_JSON)
                .content("{\"senhaAtual\":\"x\",\"nome\":\"y\",\"dias\":1}")).andExpect(status().isForbidden());
    }

    @Test
    void outroUsuarioRecebe404NosRecursosDoPrimeiro() throws Exception {
        MockMvc dono = ApiDeTeste.mvc(contexto, seguranca, token(Papel.USUARIO));
        MockMvc outro = ApiDeTeste.mvc(contexto, seguranca, token(Papel.USUARIO));
        var squad = json.readTree(dono.perform(post("/api/squads").contentType(MediaType.APPLICATION_JSON)
                .content("{\"slug\":\"meu\",\"nome\":\"Meu\"}")).andReturn().getResponse().getContentAsString());
        var nota = json.readTree(dono.perform(post("/api/docs").contentType(MediaType.APPLICATION_JSON)
                .content("{\"caminho\":\"meu/nota.md\",\"conteudoMd\":\"# Minha\"}")).andReturn().getResponse().getContentAsString());

        outro.perform(get("/api/squads/" + squad.get("id").asLong())).andExpect(status().isNotFound());
        outro.perform(get("/api/docs/" + nota.get("id").asLong())).andExpect(status().isNotFound());
        outro.perform(get("/api/docs").param("busca", "minha")).andExpect(jsonPath("$.length()").value(0));
        dono.perform(get("/api/docs/" + nota.get("id").asLong())).andExpect(status().isOk());
    }

    @Test
    void ipDoClienteVemDoBffEContaNaEscada() throws Exception {
        MockMvc bff = ApiDeTeste.mvc(contexto, seguranca, null);
        String corpo = "{\"email\":\"nao-existe@exemplo.com\",\"senha\":\"errada\"}";
        for (int i = 0; i < 5; i++)
            bff.perform(post("/api/acesso/login").header("X-Ip-Cliente", "203.0.113.5")
                    .contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().isUnauthorized());

        // o IP 203.0.113.5 esta em espera: ate um e-mail que exista e recusado, com a mesma mensagem
        Usuario u = usuarios.salvar(new Usuario(null, "Ana", "ana-" + System.nanoTime() + "@exemplo.com",
                senhas.codificar("frase longa da ana aqui"), Papel.USUARIO, true, false, Instant.now(), null, null));
        String certo = "{\"email\":\"" + u.email() + "\",\"senha\":\"frase longa da ana aqui\"}";
        bff.perform(post("/api/acesso/login").header("X-Ip-Cliente", "203.0.113.5")
                        .contentType(MediaType.APPLICATION_JSON).content(certo))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.erro", containsString("Nao foi possivel entrar")));
        bff.perform(post("/api/acesso/login").header("X-Ip-Cliente", "198.51.100.7")
                        .contentType(MediaType.APPLICATION_JSON).content(certo))
                .andExpect(status().isOk()).andExpect(jsonPath("$.resultado").value("CODIGO_ENVIADO"))
                .andExpect(jsonPath("$.sessao").doesNotExist());
    }
}
