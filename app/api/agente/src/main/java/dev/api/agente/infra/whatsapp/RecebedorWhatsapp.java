package dev.api.agente.infra.whatsapp;

import com.fasterxml.jackson.databind.JsonNode;
import dev.api.agente.core.application.EntradaWhatsapp;
import dev.api.agente.core.application.EntradaWhatsapp.Recebida;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Traduz o webhook da Evolution (evento {@code messages.upsert}) e entrega ao {@link EntradaWhatsapp} numa fila
 * pequena: o webhook responde na hora (a Evolution reenvia o que demora) e o mesmo id de mensagem so e tratado uma
 * vez. Formato conferido no codigo da v2.3.8: {@code data.key.remoteJid/fromMe/id}, {@code data.pushName} e o texto
 * em {@code data.message.conversation} (o "extendedTextMessage" ja chega convertido nele).
 */
public class RecebedorWhatsapp {
    private static final Logger LOG = Logger.getLogger(RecebedorWhatsapp.class.getName());
    static final Duration MEMORIA_IDS = Duration.ofHours(1);

    private final EntradaWhatsapp entrada;
    private final ThreadPoolExecutor fila = new ThreadPoolExecutor(2, 2, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(50), new ThreadPoolExecutor.DiscardPolicy());
    private final Map<String, Instant> vistos = new ConcurrentHashMap<>();

    public RecebedorWhatsapp(EntradaWhatsapp entrada) {
        this.entrada = entrada;
    }

    /** Aceita o evento e devolve na hora; o tratamento segue na fila. */
    public void receber(JsonNode evento) {
        traduzir(evento).filter(m -> primeiraVez(m.id())).ifPresent(m -> fila.execute(() -> {
            try {
                entrada.receber(m);
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "Falha ao tratar mensagem do WhatsApp: " + e.getClass().getSimpleName());
            }
        }));
    }

    public void desligar() {
        fila.shutdownNow();
    }

    public static Optional<Recebida> traduzir(JsonNode evento) {
        if (evento == null || !"messages.upsert".equals(evento.path("event").asText())) return Optional.empty();
        JsonNode data = evento.path("data");
        JsonNode chave = data.path("key");
        String texto = data.path("message").path("conversation").asText("");
        if (texto.isBlank()) texto = data.path("message").path("extendedTextMessage").path("text").asText("");
        if (texto.isBlank()) return Optional.empty(); // midia, figurinha, reacao: ignorado
        return Optional.of(new Recebida(evento.path("instance").asText(""), chave.path("remoteJid").asText(null),
                chave.path("fromMe").asBoolean(false), chave.path("id").asText(null), data.path("pushName").asText(null), texto));
    }

    private boolean primeiraVez(String id) {
        if (id == null || id.isBlank()) return true;
        Instant agora = Instant.now();
        if (vistos.size() > 5_000) vistos.values().removeIf(quando -> quando.isBefore(agora.minus(MEMORIA_IDS)));
        return vistos.putIfAbsent(id, agora) == null;
    }
}
