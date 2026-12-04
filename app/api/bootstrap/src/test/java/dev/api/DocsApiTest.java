package dev.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import dev.api.acesso.core.application.CredencialService;
import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.Papel;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.context.WebApplicationContext;

/** Rotas do modulo docs pela aplicacao inteira: status HTTP, corpo {"erro"} e cabecalhos de seguranca. */
@SpringBootTest
@ActiveProfiles("teste")
@Import(ApiDeTeste.class)
class DocsApiTest {

    @Autowired
    WebApplicationContext contexto;
    @Autowired
    @Qualifier("springSecurityFilterChain")
    Filter seguranca;
    @Autowired
    UsuarioRepository usuarios;
    @Autowired
    CredencialService credenciais;

    MockMvc mvc;

    @BeforeEach
    void entrar() {
        String token = ApiDeTeste.tokenDeNovoUsuario(usuarios, credenciais, "docs-" + System.nanoTime() + "@exemplo.com", Papel.USUARIO);
        mvc = ApiDeTeste.mvc(contexto, seguranca, token);
    }

    @Autowired
    ObjectMapper json;

    private ResultActions enviar(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req, String corpo)
            throws Exception {
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private JsonNode corpo(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    void fluxoCompletoDeUmaNota() throws Exception {
        JsonNode nota = corpo(enviar(post("/api/docs"),
                "{\"caminho\":\"tela-web/projects/zema/reunioes/2026-11-24-aprovacao.md\",\"conteudoMd\":\"# Aprovação de compra\\nPendente com a Zema.\",\"tags\":[\"Reuniao\"]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("ATA"))
                .andExpect(jsonPath("$.squad").value("tela-web"))
                .andExpect(jsonPath("$.projeto").value("zema"))
                .andExpect(jsonPath("$.data").value("2026-11-24"))
                .andExpect(jsonPath("$.titulo").value("Aprovação de compra"))
                .andExpect(jsonPath("$.tags[0]").value("reuniao"))
                .andExpect(jsonPath("$.versao").value(1)));
        long id = nota.get("id").asLong();

        mvc.perform(get("/api/docs").param("busca", "aprovacao"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].conteudoMd").doesNotExist())
                .andExpect(jsonPath("$[0].trecho", containsString("**")));
        mvc.perform(get("/api/docs/por-caminho").param("caminho", "tela-web/projects/zema/reunioes/2026-11-24-aprovacao.md"))
                .andExpect(jsonPath("$.id").value(id));
        mvc.perform(get("/api/docs/arvore")).andExpect(jsonPath("$[0].projetos[0].notas[0].id").value(id));

        enviar(put("/api/docs/" + id), "{\"conteudoMd\":\"# Aprovação\\nAprovado.\",\"versao\":1}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.versao").value(2));
        enviar(put("/api/docs/" + id), "{\"conteudoMd\":\"# Velha\",\"versao\":1}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.erro", containsString("recarregue")));
        enviar(put("/api/docs/" + id), "{\"conteudoMd\":\"# x\"}").andExpect(status().isBadRequest());
        mvc.perform(get("/api/docs/" + id + "/versoes")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].conteudoMd").doesNotExist());

        // anexo: tipo real conferido e download sempre como arquivo, sem rodar no navegador
        var html = new MockMultipartFile("arquivo", "fluxo.html", "text/html", "<script>alert(1)</script>".getBytes());
        JsonNode anexo = corpo(mvc.perform(multipart("/api/docs/" + id + "/anexos").file(html)).andExpect(status().isCreated()));
        mvc.perform(get("/api/anexos/" + anexo.get("id").asLong()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Security-Policy", "sandbox"));
        var exe = new MockMultipartFile("arquivo", "manual.pdf", "application/pdf", new byte[]{'M', 'Z', 0});
        mvc.perform(multipart("/api/docs/" + id + "/anexos").file(exe)).andExpect(status().isBadRequest());

        mvc.perform(get("/api/docs/exportar"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment")));

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/docs/" + id))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/docs").param("busca", "aprovacao")).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/docs/lixeira")).andExpect(jsonPath("$[0].id").value(id));
    }

    @Test
    void errosDeEntrada() throws Exception {
        enviar(post("/api/docs"), "{\"caminho\":\"../fora.md\",\"conteudoMd\":\"x\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.erro", containsString("caminho")));
        enviar(post("/api/docs"), "{\"caminho\":\"guardian/x.md\",\"conteudoMd\":\"x\",\"campoDesconhecido\":1}")
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/docs/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/docs").param("limite", "101")).andExpect(status().isBadRequest());
        enviar(post("/api/contatos"), "{\"grupo\":\"guardian\",\"nome\":\"Ana\",\"email\":\"nao-e-email\"}")
                .andExpect(status().isBadRequest());
    }
}
