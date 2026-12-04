package dev.api.agente.core.domain;

import dev.api.agente.core.application.port.ModeloIA.Mensagem;
import java.time.Instant;

/** Mensagem guardada no historico de uma conversa (o conteudo e o mesmo que o usuario viu, sem marcadores). */
public record MensagemGravada(long id, Mensagem mensagem, Instant criadaEm) { }
