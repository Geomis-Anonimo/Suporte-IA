package dev.api.agente.core.application;

import dev.api.agente.core.application.port.VinculoDiscordRepository;
import java.util.Optional;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Mensagens que chegam por DM ao bot. Quem nao vinculou a conta so pode mandar "vincular CODIGO"; o resto e ignorado
 * (sem resposta, para nao confirmar que o bot existe). Quem vinculou conversa com o Geomis como se estivesse na PWA
 * (ver {@link ConversaPorCanal}).
 */
public class AtendimentoDiscord {
    private static final Logger LOG = Logger.getLogger(AtendimentoDiscord.class.getName());
    private static final Pattern VINCULAR = Pattern.compile("^\\s*vincular\\s+(\\S+)\\s*$", Pattern.CASE_INSENSITIVE);
    static final String CANAL = "DISCORD";

    private final DiscordService discord;
    private final VinculoDiscordRepository vinculos;
    private final ConversaPorCanal conversa;

    public AtendimentoDiscord(DiscordService discord, VinculoDiscordRepository vinculos, ConversaPorCanal conversa) {
        this.discord = discord;
        this.vinculos = vinculos;
        this.conversa = conversa;
    }

    /**
     * @param avisoRespondido texto da mensagem do bot a que a pessoa respondeu ("Responder" no Discord), ou nulo
     * @return o que responder; vazio = nao responder nada
     */
    public Optional<String> receber(String discordId, String texto, String avisoRespondido) {
        if (texto == null || texto.isBlank()) return Optional.empty();
        Optional<Long> usuario = vinculos.usuarioDoDiscord(discordId);
        if (usuario.isEmpty()) return tentarVincular(discordId, texto);
        return conversa.responder(usuario.get(), CANAL, texto, avisoRespondido);
    }

    private Optional<String> tentarVincular(String discordId, String texto) {
        Matcher m = VINCULAR.matcher(texto);
        if (!m.matches()) {
            LOG.info("Mensagem de um ID do Discord nao vinculado: ignorada");
            return Optional.empty();
        }
        return Optional.of(discord.vincular(discordId, m.group(1)).isPresent()
                ? "Pronto, Discord vinculado à sua conta do Geomis. Pode conversar comigo por aqui. "
                  + "Para começar uma conversa do zero, mande \"nova\"."
                : "Código inválido ou vencido. Gere outro no Perfil da PWA (vale 10 minutos).");
    }
}
