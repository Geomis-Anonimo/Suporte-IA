package dev.api.agente.presentation.controller;

import com.fasterxml.jackson.databind.JsonNode;
import dev.api.agente.infra.whatsapp.EvolutionHttp;
import dev.api.agente.infra.whatsapp.RecebedorWhatsapp;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Webhook da Evolution (so pela rede interna; sem BFF e sem usuario, ver FiltroDeAutenticacao.ENTRADA). Sem o
 * segredo certo no cabecalho, 401 e nada e lido. Com ele, responde 200 na hora e trata em fila.
 */
@RestController
public class EntradaWhatsappController {
    private final RecebedorWhatsapp recebedor;
    private final byte[] segredo;

    public EntradaWhatsappController(RecebedorWhatsapp recebedor,
                                     @Value("${agente.whatsapp.webhook-segredo:}") String segredo) {
        this.recebedor = recebedor;
        this.segredo = segredo == null ? new byte[0] : segredo.strip().getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping("/api/entrada/whatsapp")
    public ResponseEntity<Void> receber(@RequestHeader(value = EvolutionHttp.CABECALHO_SEGREDO, required = false) String informado,
                                        @RequestBody(required = false) JsonNode evento) {
        if (segredo.length < 32 || informado == null
                || !MessageDigest.isEqual(segredo, informado.getBytes(StandardCharsets.UTF_8))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        recebedor.receber(evento);
        return ResponseEntity.ok().build();
    }
}
