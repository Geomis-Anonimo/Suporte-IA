package dev.api.agente.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.api.agente.core.application.EntradaWhatsapp.Recebida;
import dev.api.agente.infra.whatsapp.RecebedorWhatsapp;
import org.junit.jupiter.api.Test;

/** Traducao do webhook da Evolution (formato conferido no codigo da v2.3.8). */
class RecebedorWhatsappTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void traduzMensagemDeTexto() throws Exception {
        var evento = json.readTree("""
                {"event":"messages.upsert","instance":"geomis-1","apikey":"nao-usado",
                 "data":{"key":{"remoteJid":"120363000000000002@g.us","fromMe":false,"id":"ABC",
                                "participant":"5511999999999@s.whatsapp.net"},
                         "pushName":"Fulano","message":{"conversation":"caiu a producao"},"messageType":"conversation"}}""");

        assertThat(RecebedorWhatsapp.traduzir(evento)).contains(
                new Recebida("geomis-1", "120363000000000002@g.us", false, "ABC", "Fulano", "caiu a producao"));
    }

    @Test
    void ignoraOutrosEventosEMensagemSemTexto() throws Exception {
        assertThat(RecebedorWhatsapp.traduzir(json.readTree("{\"event\":\"connection.update\",\"data\":{}}"))).isEmpty();
        assertThat(RecebedorWhatsapp.traduzir(json.readTree("""
                {"event":"messages.upsert","instance":"geomis-1",
                 "data":{"key":{"remoteJid":"x@g.us","fromMe":false,"id":"1"},"message":{"imageMessage":{}}}}"""))).isEmpty();
        assertThat(RecebedorWhatsapp.traduzir(null)).isEmpty();
    }
}
