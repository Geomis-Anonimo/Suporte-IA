package dev.api.agente.core.domain;

import java.time.Instant;

/**
 * Uma conversa com o agente. {@code canal}: de onde veio (PWA hoje; Discord e WhatsApp nas proximas entregas).
 * {@code titulo}: o comeco da primeira mensagem, para a lista de conversas.
 */
public record Conversa(Long id, String canal, String titulo, Instant criadaEm, Instant atualizadaEm) {
    public static final int MAX_TITULO = 60;

    public static String tituloDe(String primeiraMensagem) {
        String t = primeiraMensagem.strip().replaceAll("\\s+", " ");
        return t.length() > MAX_TITULO ? t.substring(0, MAX_TITULO - 3) + "..." : t;
    }
}
