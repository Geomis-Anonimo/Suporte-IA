package dev.api.agente.infra.whatsapp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.api.agente.core.application.port.WhatsappGateway;
import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Evolution API v2 (testado contra a v2.3.8), so pela rede interna, com a chave global no cabecalho {@code apikey}.
 * A instancia nasce sem marcar mensagens como lidas, sem "online" e sem baixar o historico; o webhook manda so
 * MESSAGES_UPSERT, com o segredo no cabecalho {@link #CABECALHO_SEGREDO}. Erros viram mensagens fixas (nada do
 * servico volta para a tela) e nada de conteudo vai para o log.
 */
public class EvolutionHttp implements WhatsappGateway {
    public static final String CABECALHO_SEGREDO = "X-Webhook-Segredo";
    private static final Logger LOG = Logger.getLogger(EvolutionHttp.class.getName());
    static final int TENTATIVAS_QR = 4;

    private record Resposta(int status, JsonNode corpo) {
        boolean ok() { return status / 100 == 2; }
    }

    private final String url;
    private final String chave;
    private final String webhookUrl;
    private final String webhookSegredo;
    private final ObjectMapper json;
    private final RestClient http;

    public EvolutionHttp(String url, String chave, String webhookUrl, String webhookSegredo, ObjectMapper json) {
        this.url = url == null ? "" : url.strip().replaceAll("/+$", "");
        this.chave = chave == null ? "" : chave.strip();
        this.webhookUrl = webhookUrl == null ? "" : webhookUrl.strip();
        this.webhookSegredo = webhookSegredo == null ? "" : webhookSegredo.strip();
        this.json = json;
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(5)).build());
        fabrica.setReadTimeout(Duration.ofSeconds(30));
        this.http = RestClient.builder().requestFactory(fabrica).build();
    }

    /** Sem endereco, chave ou segredo do webhook, o WhatsApp fica desligado nesta instalacao. */
    public boolean configurado() {
        return !url.isEmpty() && chave.length() >= 32 && webhookSegredo.length() >= 32 && !webhookUrl.isEmpty();
    }

    @Override
    public Estado estado(String instancia) {
        if (!configurado()) return Estado.DESCONECTADO;
        Resposta r = chamar(HttpMethod.GET, "/instance/connectionState/" + instancia, null);
        if (r.status() == 404) return Estado.DESCONECTADO;
        exigirOk(r, "consultar o estado");
        return switch (r.corpo().path("instance").path("state").asText("")) {
            case "open" -> Estado.CONECTADO;
            case "connecting" -> Estado.AGUARDANDO_QR;
            default -> Estado.DESCONECTADO;
        };
    }

    @Override
    public Optional<String> conectar(String instancia) {
        if (!configurado()) throw new WhatsappIndisponivelException("WhatsApp nao configurado nesta instalacao");
        Resposta estado = chamar(HttpMethod.GET, "/instance/connectionState/" + instancia, null);
        if (estado.status() == 404) criar(instancia);
        else exigirOk(estado, "consultar o estado");
        configurarWebhook(instancia);
        if ("open".equals(estado.corpo().path("instance").path("state").asText(""))) return Optional.empty();

        // o QR leva uns segundos para nascer depois de abrir a conexao: tenta algumas vezes
        for (int tentativa = 0; tentativa < TENTATIVAS_QR; tentativa++) {
            Resposta r = chamar(HttpMethod.GET, "/instance/connect/" + instancia, null);
            exigirOk(r, "pedir o QR code");
            if ("open".equals(r.corpo().path("instance").path("state").asText(""))) return Optional.empty();
            String qr = r.corpo().path("base64").asText("");
            if (!qr.isEmpty()) return Optional.of(qr.startsWith("data:image/png;base64,") ? qr : "data:image/png;base64," + qr);
            esperar();
        }
        throw new WhatsappIndisponivelException("O WhatsApp ainda nao gerou o QR code; tente de novo");
    }

    private static void esperar() {
        try {
            Thread.sleep(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new WhatsappIndisponivelException("Interrompido");
        }
    }

    @Override
    public void desconectar(String instancia) {
        if (!configurado()) return;
        Resposta r = chamar(HttpMethod.DELETE, "/instance/delete/" + instancia, null);
        if (r.status() != 404) exigirOk(r, "desconectar");
    }

    @Override
    public List<Grupo> grupos(String instancia) {
        if (!configurado()) throw new WhatsappIndisponivelException("WhatsApp nao configurado nesta instalacao");
        Resposta r = chamar(HttpMethod.GET, "/group/fetchAllGroups/" + instancia + "?getParticipants=false", null);
        exigirOk(r, "listar os grupos");
        List<Grupo> grupos = new ArrayList<>();
        for (JsonNode g : r.corpo()) {
            String jid = g.path("id").asText("");
            if (jid.endsWith("@g.us")) grupos.add(new Grupo(jid, g.path("subject").asText(jid)));
        }
        grupos.sort((a, b) -> a.nome().compareToIgnoreCase(b.nome()));
        return grupos;
    }

    @Override
    public String enviarTexto(String instancia, String jid, String texto) {
        if (!configurado()) throw new WhatsappIndisponivelException("WhatsApp nao configurado nesta instalacao");
        ObjectNode corpo = json.createObjectNode().put("number", jid).put("text", texto);
        Resposta r = chamar(HttpMethod.POST, "/message/sendText/" + instancia, corpo);
        exigirOk(r, "enviar a mensagem");
        return r.corpo().path("key").path("id").asText(null);
    }

    private void criar(String instancia) {
        ObjectNode corpo = json.createObjectNode()
                .put("instanceName", instancia)
                .put("integration", "WHATSAPP-BAILEYS")
                .put("qrcode", false)
                .put("readMessages", false)    // nunca marca como lida
                .put("readStatus", false)
                .put("alwaysOnline", false)
                .put("syncFullHistory", false) // nao baixa o historico
                .put("groupsIgnore", false)    // quem decide o que e lido e a lista de monitorados
                .put("rejectCall", false);
        exigirOk(chamar(HttpMethod.POST, "/instance/create", corpo), "criar a conexao");
    }

    private void configurarWebhook(String instancia) {
        ObjectNode webhook = json.createObjectNode()
                .put("enabled", true)
                .put("url", webhookUrl)
                .put("byEvents", false)
                .put("base64", false);
        webhook.putObject("headers").put(CABECALHO_SEGREDO, webhookSegredo);
        webhook.putArray("events").add("MESSAGES_UPSERT");
        ObjectNode corpo = json.createObjectNode();
        corpo.set("webhook", webhook);
        exigirOk(chamar(HttpMethod.POST, "/webhook/set/" + instancia, corpo), "configurar o recebimento");
    }

    private Resposta chamar(HttpMethod metodo, String caminho, ObjectNode corpo) {
        try {
            var req = http.method(metodo).uri(url + caminho).header("apikey", chave);
            if (corpo != null) req = req.contentType(MediaType.APPLICATION_JSON).body(corpo.toString());
            return req.exchange((pedido, res) -> {
                byte[] bytes = res.getBody().readAllBytes();
                JsonNode lido;
                try {
                    lido = bytes.length == 0 ? json.createObjectNode() : json.readTree(new String(bytes, StandardCharsets.UTF_8));
                } catch (IOException e) {
                    lido = json.createObjectNode();
                }
                return new Resposta(res.getStatusCode().value(), lido);
            });
        } catch (RuntimeException e) {
            LOG.warning("WhatsApp (Evolution) inacessivel: " + e.getClass().getSimpleName());
            throw new WhatsappIndisponivelException("O servico do WhatsApp nao respondeu");
        }
    }

    private static void exigirOk(Resposta r, String acao) {
        if (r.ok()) return;
        LOG.warning("WhatsApp (Evolution) recusou " + acao + ": HTTP " + r.status());
        throw new WhatsappIndisponivelException("Nao foi possivel " + acao + " no WhatsApp (HTTP " + r.status() + ")");
    }
}
