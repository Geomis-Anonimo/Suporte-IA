package dev.api.agente.core.application.port;

import java.util.Optional;

/** Estado do bot do Discord (um so para a instalacao inteira). */
public interface BotDiscord {

    /** Nome do bot quando conectado; vazio se desligado (sem DISCORD_BOT_TOKEN) ou fora do ar. */
    Optional<String> nome();
}
