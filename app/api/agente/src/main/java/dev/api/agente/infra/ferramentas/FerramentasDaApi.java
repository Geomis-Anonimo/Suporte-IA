package dev.api.agente.infra.ferramentas;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.api.agente.core.application.port.ExecutorDeFerramentas;
import dev.api.agente.core.application.port.ModeloIA.ChamadaFerramenta;
import dev.api.agente.core.application.port.ModeloIA.Ferramenta;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Ferramentas do agente, executadas pelas rotas da propria api em 127.0.0.1 com a credencial de quem conversa:
 * mesmas validacoes, mesmas permissoes e o mesmo isolamento por usuario. So caminhos fixos (o modelo nunca escolhe
 * URL), so campos de uma lista permitida e nenhuma exclusao. O resultado volta para o modelo como dado (e passa
 * pelo proxy de saida na proxima chamada).
 */
public class FerramentasDaApi implements ExecutorDeFerramentas {
    static final int MAX_CONTEUDO = 6000;

    private static final List<Ferramenta> DEFINICOES = List.of(
            new Ferramenta("listar_squads", "Lista os squads (times) do usuario, com id, slug e contagem de tarefas por status.",
                    """
                    {"type":"object","properties":{}}"""),
            new Ferramenta("listar_tarefas", "Lista tarefas do board, com filtros opcionais.",
                    """
                    {"type":"object","properties":{
                      "squadId":{"type":"integer","description":"id do squad (use listar_squads)"},
                      "status":{"type":"string","enum":["A_FAZER","FAZENDO","BLOQUEADO","FEITO"]},
                      "busca":{"type":"string","description":"texto no titulo, descricao ou tags"}}}"""),
            new Ferramenta("criar_tarefa", "Cria uma tarefa no fim da coluna A_FAZER do squad.",
                    """
                    {"type":"object","required":["squadId","titulo"],"properties":{
                      "squadId":{"type":"integer"},
                      "projetoId":{"type":"integer","description":"opcional; precisa ser do mesmo squad"},
                      "titulo":{"type":"string","description":"curto e acionavel"},
                      "descricao":{"type":"string"},
                      "prioridade":{"type":"string","enum":["ALTA","MEDIA","BAIXA"]},
                      "tags":{"type":"array","items":{"type":"string"}}}}"""),
            new Ferramenta("mover_tarefa", "Move uma tarefa para outra coluna. BLOQUEADO exige motivoBloqueio.",
                    """
                    {"type":"object","required":["id","status"],"properties":{
                      "id":{"type":"integer"},
                      "status":{"type":"string","enum":["A_FAZER","FAZENDO","BLOQUEADO","FEITO"]},
                      "motivoBloqueio":{"type":"string"}}}"""),
            new Ferramenta("listar_lembretes", "Lista os lembretes ativos, com a proxima ocorrencia.",
                    """
                    {"type":"object","properties":{}}"""),
            new Ferramenta("criar_lembrete", "Cria um lembrete que avisa o usuario antes do horario (fuso America/Sao_Paulo).",
                    """
                    {"type":"object","required":["titulo","recorrencia"],"properties":{
                      "titulo":{"type":"string"},
                      "mensagem":{"type":"string","description":"texto do aviso, em linguagem natural"},
                      "antecedenciaMin":{"type":"integer","description":"minutos antes; padrao 5"},
                      "recorrencia":{"type":"object","required":["tipo"],"properties":{
                        "tipo":{"type":"string","enum":["UNICA","DIARIA","SEMANAL","MENSAL"]},
                        "dataHora":{"type":"string","description":"so UNICA: AAAA-MM-DDTHH:MM:SS"},
                        "hora":{"type":"string","description":"DIARIA/SEMANAL/MENSAL: HH:MM"},
                        "diaSemana":{"type":"string","enum":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"]},
                        "diaMes":{"type":"integer"}}}}}"""),
            new Ferramenta("buscar_notas", "Busca nas notas de projeto (atas, dailies, READMEs) por texto, sem acento.",
                    """
                    {"type":"object","required":["busca"],"properties":{
                      "busca":{"type":"string"},
                      "squad":{"type":"string","description":"slug do time, opcional"}}}"""),
            new Ferramenta("ler_nota", "Le uma nota inteira pelo caminho (ex.: guardian/projects/x/README.md).",
                    """
                    {"type":"object","required":["caminho"],"properties":{"caminho":{"type":"string"}}}"""),
            new Ferramenta("listar_grupos_whatsapp", "Lista os grupos do WhatsApp do usuario (jid e nome), para escolher o que monitorar.",
                    """
                    {"type":"object","properties":{}}"""),
            new Ferramenta("listar_monitorados", "Lista os grupos e contatos do WhatsApp que o Geomis monitora (id, jid, nome, modo, ativo).",
                    """
                    {"type":"object","properties":{}}"""),
            new Ferramenta("monitorar", "Passa a monitorar um grupo ou contato do WhatsApp e avisar o usuario.",
                    """
                    {"type":"object","required":["jid","nome"],"properties":{
                      "jid":{"type":"string","description":"use listar_grupos_whatsapp; ex.: 1203...@g.us"},
                      "nome":{"type":"string"},
                      "modo":{"type":"string","enum":["TODAS","IMPORTANTES"],"description":"IMPORTANTES (padrao): so mensagens com palavras-chave"}}}"""),
            new Ferramenta("parar_de_monitorar", "Para de monitorar um grupo ou contato (desativa; da para reativar na tela Canais).",
                    """
                    {"type":"object","required":["id"],"properties":{"id":{"type":"integer","description":"use listar_monitorados"}}}"""));

    private final ObjectMapper json;
    private final Environment ambiente;
    private final String servicoToken;
    private final RestClient http;

    public FerramentasDaApi(ObjectMapper json, Environment ambiente, String servicoToken) {
        this.json = json;
        this.ambiente = ambiente;
        this.servicoToken = servicoToken == null ? "" : servicoToken;
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(5)).build());
        fabrica.setReadTimeout(Duration.ofSeconds(30));
        this.http = RestClient.builder().requestFactory(fabrica).build();
    }

    @Override
    public List<Ferramenta> ferramentas() {
        return DEFINICOES;
    }

    @Override
    public Resultado executar(ChamadaFerramenta chamada, String credencial) {
        JsonNode args;
        try {
            args = chamada.argumentos() == null || chamada.argumentos().isBlank()
                    ? json.createObjectNode() : json.readTree(chamada.argumentos());
        } catch (JsonProcessingException e) {
            return erro(chamada.nome(), "argumentos nao sao um JSON valido");
        }
        if (!args.isObject()) return erro(chamada.nome(), "argumentos devem ser um objeto JSON");
        return switch (chamada.nome()) {
            case "listar_squads" -> get("/api/squads", Map.of(), credencial, "Consultou os squads");
            case "listar_tarefas" -> get("/api/tarefas", parametros(args, "squadId", "status", "busca"), credencial,
                    "Consultou as tarefas");
            case "criar_tarefa" -> post("/api/tarefas", campos(args, "squadId", "projetoId", "titulo", "descricao",
                    "prioridade", "tags"), credencial, r -> "Criou a tarefa #" + r.path("id").asText() + ": " + r.path("titulo").asText());
            case "mover_tarefa" -> args.path("id").canConvertToLong()
                    ? post("/api/tarefas/" + args.path("id").asLong() + "/mover", campos(args, "status", "motivoBloqueio"),
                    credencial, r -> "Moveu a tarefa #" + r.path("id").asText() + " para " + r.path("status").asText())
                    : erro(chamada.nome(), "id da tarefa invalido");
            case "listar_lembretes" -> get("/api/lembretes", Map.of("ativo", "true"), credencial, "Consultou os lembretes");
            case "criar_lembrete" -> post("/api/lembretes", campos(args, "titulo", "mensagem", "antecedenciaMin", "recorrencia"),
                    credencial, r -> "Criou o lembrete #" + r.path("id").asText() + ": " + r.path("titulo").asText());
            case "buscar_notas" -> get("/api/docs", comLimite(parametros(args, "busca", "squad")), credencial,
                    "Buscou nas notas");
            case "ler_nota" -> get("/api/docs/por-caminho", parametros(args, "caminho"), credencial, "Leu uma nota");
            case "listar_grupos_whatsapp" -> get("/api/agente/whatsapp/grupos", Map.of(), credencial, "Consultou os grupos do WhatsApp");
            case "listar_monitorados" -> get("/api/agente/whatsapp/monitorados", Map.of(), credencial, "Consultou os monitorados");
            case "monitorar" -> post("/api/agente/whatsapp/monitorados", campos(args, "jid", "nome", "modo"), credencial,
                    r -> "Passou a monitorar " + r.path("nome").asText() + " (" + r.path("modo").asText() + ")");
            case "parar_de_monitorar" -> args.path("id").canConvertToLong()
                    ? enviar(HttpMethod.PUT, "/api/agente/whatsapp/monitorados/" + args.path("id").asLong(),
                    json.createObjectNode().put("ativo", false), credencial, r -> "Parou de monitorar " + r.path("nome").asText())
                    : erro(chamada.nome(), "id do monitorado invalido");
            default -> erro(chamada.nome(), "ferramenta desconhecida");
        };
    }

    private Resultado get(String caminho, Map<String, String> parametros, String credencial, String resumo) {
        UriComponentsBuilder uri = UriComponentsBuilder.fromUriString(base() + caminho);
        parametros.forEach(uri::queryParam);
        return http.get()
                .uri(uri.encode().build().toUri())
                .headers(h -> cabecalhos(h, credencial))
                .exchange((req, res) -> resultado(res.getStatusCode().is2xxSuccessful(),
                        new String(res.getBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8), r -> resumo));
    }

    private Resultado post(String caminho, ObjectNode corpo, String credencial,
                           java.util.function.Function<JsonNode, String> resumo) {
        return enviar(HttpMethod.POST, caminho, corpo, credencial, resumo);
    }

    private Resultado enviar(HttpMethod metodo, String caminho, ObjectNode corpo, String credencial,
                             java.util.function.Function<JsonNode, String> resumo) {
        return http.method(metodo)
                .uri(base() + caminho)
                .contentType(MediaType.APPLICATION_JSON)
                .headers(h -> cabecalhos(h, credencial))
                .body(corpo.toString())
                .exchange((req, res) -> resultado(res.getStatusCode().is2xxSuccessful(),
                        new String(res.getBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8), resumo));
    }

    private Resultado resultado(boolean ok, String corpo, java.util.function.Function<JsonNode, String> resumo) {
        String conteudo = corpo.length() > MAX_CONTEUDO ? corpo.substring(0, MAX_CONTEUDO) + " ...(cortado)" : corpo;
        if (!ok) return new Resultado(false, conteudo, "Falhou: " + mensagemDeErro(corpo));
        try {
            return new Resultado(true, conteudo, resumo.apply(json.readTree(corpo)));
        } catch (JsonProcessingException e) {
            return new Resultado(true, conteudo, resumo.apply(json.createObjectNode()));
        }
    }

    private String mensagemDeErro(String corpo) {
        try {
            String erro = json.readTree(corpo).path("erro").asText("");
            return erro.isBlank() ? "erro na api" : erro;
        } catch (JsonProcessingException e) {
            return "erro na api";
        }
    }

    private static Resultado erro(String ferramenta, String motivo) {
        return new Resultado(false, "{\"erro\":\"" + motivo + "\"}", "Falhou (" + ferramenta + "): " + motivo);
    }

    /** So os campos permitidos de cada ferramenta seguem para a api (o resto e ignorado). */
    private ObjectNode campos(JsonNode args, String... permitidos) {
        ObjectNode corpo = json.createObjectNode();
        for (String campo : permitidos) if (args.has(campo) && !args.get(campo).isNull()) corpo.set(campo, args.get(campo));
        return corpo;
    }

    private static Map<String, String> parametros(JsonNode args, String... permitidos) {
        Map<String, String> p = new LinkedHashMap<>();
        for (String campo : permitidos) {
            JsonNode v = args.get(campo);
            if (v != null && v.isValueNode() && !v.isNull() && !v.asText().isBlank()) p.put(campo, v.asText());
        }
        return p;
    }

    private static Map<String, String> comLimite(Map<String, String> p) {
        p.put("limite", "5");
        return p;
    }

    private void cabecalhos(HttpHeaders h, String credencial) {
        if (credencial != null) h.set(HttpHeaders.AUTHORIZATION, credencial);
        if (!servicoToken.isEmpty()) h.set("X-Servico-Token", servicoToken);
    }

    /** A propria api, pela interface local (a porta real so e conhecida depois da subida). */
    private String base() {
        return "http://127.0.0.1:" + ambiente.getProperty("local.server.port", ambiente.getProperty("server.port", "8080"));
    }
}
