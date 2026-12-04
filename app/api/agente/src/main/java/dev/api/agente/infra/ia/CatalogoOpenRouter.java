package dev.api.agente.infra.ia;

import com.fasterxml.jackson.databind.JsonNode;
import dev.api.agente.core.application.SegredosDoUsuario;
import dev.api.agente.core.application.port.CatalogoDeModelos;
import dev.api.agente.core.application.port.ModeloIA.Conexao;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/** Lista de modelos e uso da chave do OpenRouter (GET {urlBase}/models e /key). Confirmar os caminhos na doc do OpenRouter. */
public class CatalogoOpenRouter implements CatalogoDeModelos {
    private static final BigDecimal MILHAO = BigDecimal.valueOf(1_000_000);

    private final SegredosDoUsuario segredos;

    public CatalogoOpenRouter(SegredosDoUsuario segredos) {
        this.segredos = segredos;
    }

    @Override
    public List<ModeloDisponivel> modelos(Conexao c) {
        JsonNode dados = buscar(c, "/models").path("data");
        List<ModeloDisponivel> modelos = new ArrayList<>();
        for (JsonNode m : dados) {
            boolean aceitaFerramentas = false;
            for (JsonNode p : m.path("supported_parameters")) aceitaFerramentas |= "tools".equals(p.asText());
            if (!aceitaFerramentas) continue;
            modelos.add(new ModeloDisponivel(m.path("id").asText(), m.path("name").asText(),
                    porMilhao(m.path("pricing").path("prompt")), porMilhao(m.path("pricing").path("completion"))));
        }
        modelos.sort(Comparator.comparing(ModeloDisponivel::nome, String.CASE_INSENSITIVE_ORDER));
        return modelos;
    }

    @Override
    public UsoDaChave usoDaChave(Conexao c) {
        JsonNode dados = buscar(c, "/key").path("data");
        return new UsoDaChave(dados.path("usage").decimalValue(),
                dados.path("limit").isNull() || dados.path("limit").isMissingNode() ? null : dados.path("limit").decimalValue());
    }

    private JsonNode buscar(Conexao c, String caminho) {
        try {
            return RestClient.builder()
                    .requestFactory(ClienteHttp.fabrica())
                    .requestInterceptor(new GuardaFinal(segredos.valores()))
                    .baseUrl(c.urlBase())
                    .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + c.chave())
                    .defaultStatusHandler(HttpStatusCode::isError, (req, res) -> {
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
