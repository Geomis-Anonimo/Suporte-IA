package dev.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.api.acesso.core.application.CredencialService;
import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.Papel;
import dev.api.agente.core.application.port.ModeloIA;
import dev.api.agente.core.application.port.ModeloIA.ChamadaFerramenta;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

/**
 * Criterio de aceite da E3, com a api de verdade escutando numa porta: "cria uma tarefa..." faz o modelo pedir a
 * ferramenta, a ferramenta chama a propria api com o login de quem conversa, e a tarefa aparece no board.
 * So o modelo e falso (nao ha chamada a provedor externo).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("teste")
@Import({ApiDeTeste.class, AgenteApiTest.Roteiro.class})
class AgenteApiTest {

    /** Modelo com roteiro: 1a chamada pede criar_tarefa no squad informado; depois responde em texto. */
    static class ModeloComRoteiro implements ModeloIA {
        volatile long squadId;
        final List<List<Mensagem>> recebidos = new ArrayList<>();

        @Override
        public Resposta responder(Conexao conexao, List<Mensagem> mensagens, List<Ferramenta> ferramentas, int maxTokens) {
            recebidos.add(mensagens);
            boolean jaExecutou = mensagens.stream().anyMatch(m -> m.papel() == Papel2.FERRAMENTA);
            if (!jaExecutou) {
                String args = "{\"squadId\":" + squadId + ",\"titulo\":\"Revisar a GMUD\",\"tags\":[\"gmud\"],\"campoInvasor\":1}";
                return new Resposta("", List.of(new ChamadaFerramenta("call_1", "criar_tarefa", args)), 0);
            }
            return new Resposta("Criei a tarefa no guardian.", List.of(), 0);
        }
    }

    /** Apelido para nao conflitar com o Papel do modulo acesso. */
    private interface Papel2 {
        ModeloIA.Papel FERRAMENTA = ModeloIA.Papel.FERRAMENTA;
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Roteiro {
        @Bean
        @Primary
        ModeloComRoteiro modeloComRoteiro() { return new ModeloComRoteiro(); }
    }

    @LocalServerPort
    int porta;
    @Autowired
    UsuarioRepository usuarios;
    @Autowired
    CredencialService credenciais;
    @Autowired
    ModeloComRoteiro modelo;
    @Autowired
    ObjectMapper json;

    private RestClient cliente(String token) {
        return RestClient.builder().baseUrl("http://127.0.0.1:" + porta)
                .defaultHeader("X-Servico-Token", ApiDeTeste.SERVICO)
                .defaultHeader("Authorization", "Bearer " + token)
                .build();
    }

    private JsonNode post(RestClient c, String rota, String corpo) throws Exception {
        String r = c.post().uri(rota).contentType(MediaType.APPLICATION_JSON).body(corpo).retrieve().body(String.class);
        return json.readTree(r);
    }

    @Test
    void criaATarefaPelaConversaComOLoginDeQuemConversa() throws Exception {
        String token = ApiDeTeste.tokenDeNovoUsuario(usuarios, credenciais, "agente-" + System.nanoTime() + "@exemplo.com",
                Papel.USUARIO);
        RestClient api = cliente(token);
        modelo.squadId = post(api, "/api/squads", "{\"slug\":\"guardian\",\"nome\":\"Guardian\"}").get("id").asLong();
        long provedor = post(api, "/api/agente/provedores",
                "{\"tipo\":\"PERSONALIZADO\",\"nome\":\"P\",\"urlBase\":\"https://8.8.8.8/v1\",\"modelo\":\"m\"}").get("id").asLong();
        api.put().uri("/api/agente/provedores/" + provedor + "/chave").contentType(MediaType.APPLICATION_JSON)
                .body("{\"chave\":\"chave-do-provedor-123\"}").retrieve().toBodilessEntity();
        post(api, "/api/agente/provedores/" + provedor + "/ativar", "{}");
        long conversa = post(api, "/api/agente/conversas", "{}").get("id").asLong();

        JsonNode r = post(api, "/api/agente/conversas/" + conversa + "/mensagens",
                "{\"texto\":\"Cria uma tarefa no guardian pra revisar a GMUD\"}");

        assertThat(r.path("mensagem").path("texto").asText()).isEqualTo("Criei a tarefa no guardian.");
        assertThat(r.path("acoes").get(0).path("ok").asBoolean()).isTrue();
        assertThat(r.path("acoes").get(0).path("resumo").asText()).startsWith("Criou a tarefa #").endsWith("Revisar a GMUD");
        JsonNode tarefas = json.readTree(api.get().uri("/api/tarefas?squadId=" + modelo.squadId).retrieve().body(String.class));
        assertThat(tarefas).hasSize(1);
        assertThat(tarefas.get(0).path("titulo").asText()).isEqualTo("Revisar a GMUD");
        assertThat(tarefas.get(0).path("tags").get(0).asText()).isEqualTo("gmud");

        // outro usuario nao enxerga a tarefa criada pela ferramenta
        String outro = ApiDeTeste.tokenDeNovoUsuario(usuarios, credenciais, "outro-" + System.nanoTime() + "@exemplo.com",
                Papel.USUARIO);
        assertThat(json.readTree(cliente(outro).get().uri("/api/tarefas").retrieve().body(String.class))).isEmpty();
    }
}
