package dev.api.agente.infra.ia;

import com.fasterxml.jackson.databind.JsonNode;
import dev.api.agente.core.application.SegredosDoUsuario;
import dev.api.agente.core.application.port.CatalogoDeModelos;
import dev.api.agente.core.application.port.ModeloIA.Conexao;
import dev.api.agente.core.domain.TipoProvedor;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * Lista de modelos de cada provedor nativo (GET {urlBase}/models) e uso da chave do OpenRouter (GET /key).
 * So o OpenRouter informa preco e se o modelo aceita ferramentas; nos demais a lista e filtrada pelo nome, para
 * deixar so modelos de conversa (sem audio, imagem, embeddings etc.).
 */
public class CatalogoDeModelosHttp implements CatalogoDeModelos {
    private static final BigDecimal MILHAO = BigDecimal.valueOf(1_000_000);
    private static final String VERSAO_ANTHROPIC = "2023-06-01";
    private static final Pattern FORA_DE_CONVERSA =
            Pattern.compile("audio|realtime|tts|transcribe|image|imagen|search|instruct|embedding|live|aqa|veo");
    private static final Pattern CONVERSA_OPENAI = Pattern.compile("^(gpt-|o\\d|chatgpt-)");

    private final SegredosDoUsuario segredos;

    public CatalogoDeModelosHttp(SegredosDoUsuario segredos) {
        this.segredos = segredos;
    }

    @Override
    public List<ModeloDisponivel> modelos(Conexao c) {
        List<ModeloDisponivel> modelos = switch (c.tipo()) {
            case OPENROUTER -> openRouter(buscar(c, "/models").path("data"));
            case ANTHROPIC -> anthropic(buscar(c, "/models?limit=1000").path("data"));
            case OPENAI -> soConversa(buscar(c, "/models").path("data"), CONVERSA_OPENAI, "");
            case GEMINI -> soConversa(buscar(c, "/models").path("data"), Pattern.compile("^gemini"), "models/");
            case PERSONALIZADO -> throw new IllegalArgumentException("o personalizado nao tem lista de modelos");
        };
        modelos.sort(Comparator.comparing(ModeloDisponivel::nome, String.CASE_INSENSITIVE_ORDER));
        return modelos;
    }

    @Override
    public UsoDaChave usoDaChave(Conexao c) {
        JsonNode dados = buscar(c, "/key").path("data");
        return new UsoDaChave(dados.path("usage").decimalValue(),
                dados.path("limit").isNull() || dados.path("limit").isMissingNode() ? null : dados.path("limit").decimalValue());
    }

    /** So modelos que aceitam ferramentas, com preco por 1 milhao de tokens. */
    private static List<ModeloDisponivel> openRouter(JsonNode dados) {
        List<ModeloDisponivel> modelos = new ArrayList<>();
        for (JsonNode m : dados) {
            boolean aceitaFerramentas = false;
            for (JsonNode p : m.path("supported_parameters")) aceitaFerramentas |= "tools".equals(p.asText());
            if (!aceitaFerramentas) continue;
            modelos.add(new ModeloDisponivel(m.path("id").asText(), m.path("name").asText(),
                    porMilhao(m.path("pricing").path("prompt")), porMilhao(m.path("pricing").path("completion"))));
        }
        return modelos;
    }

    private static List<ModeloDisponivel> anthropic(JsonNode dados) {
        List<ModeloDisponivel> modelos = new ArrayList<>();
        for (JsonNode m : dados) {
            String id = m.path("id").asText();
            String nome = m.path("display_name").asText(id);
            modelos.add(new ModeloDisponivel(id, nome.isBlank() ? id : nome, null, null));
        }
        return modelos;
    }

    /** OpenAI e Gemini: a lista traz todo tipo de modelo; ficam os de conversa. O Gemini prefixa o id com "models/". */
    private static List<ModeloDisponivel> soConversa(JsonNode dados, Pattern conversa, String prefixo) {
        List<ModeloDisponivel> modelos = new ArrayList<>();
        for (JsonNode m : dados) {
            String id = m.path("id").asText();
            if (id.startsWith(prefixo)) id = id.substring(prefixo.length());
            String minusculo = id.toLowerCase(Locale.ROOT);
            if (conversa.matcher(minusculo).find() && !FORA_DE_CONVERSA.matcher(minusculo).find())
                modelos.add(new ModeloDisponivel(id, id, null, null));
        }
        return modelos;
    }

    private JsonNode buscar(Conexao c, String caminho) {
        RestClient.Builder http = SpringAi.http(segredos).baseUrl(c.urlBase());
        if (c.tipo() == TipoProvedor.ANTHROPIC)
            http.defaultHeader("x-api-key", c.chave()).defaultHeader("anthropic-version", VERSAO_ANTHROPIC);
        else
            http.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + c.chave());
        try {
            return http.defaultStatusHandler(HttpStatusCode::isError, (req, res) -> {
                        throw ErrosDoProvedor.traduzir(res.getStatusCode());
                    })
                    .build()
                    .get().uri(caminho).retrieve().body(JsonNode.class);
        } catch (ResourceAccessException e) {
            throw new FalhaTemporariaException("O provedor de IA nao respondeu a tempo");
        }
    }

    private static BigDecimal porMilhao(JsonNode precoPorToken) {
        if (precoPorToken.isMissingNode() || precoPorToken.isNull()) return null;
        try {
            return new BigDecimal(precoPorToken.asText()).multiply(MILHAO).stripTrailingZeros();
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
