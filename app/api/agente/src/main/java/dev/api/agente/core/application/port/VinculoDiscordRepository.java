package dev.api.agente.core.application.port;

import java.time.Instant;
import java.util.Optional;

/**
 * Vinculo usuario <-> conta do Discord. Os tres primeiros metodos sao do usuario da sessao; os demais sao do bot
 * (processo do sistema), que so conhece o ID de quem escreveu.
 */
public interface VinculoDiscordRepository {

    /** ID do Discord vinculado ao usuario da sessao. */
    Optional<String> discordDoUsuarioAtual();

    /** Guarda (ou troca) o codigo pendente do usuario da sessao. */
    void guardarCodigo(String codigoHash, Instant expiraEm);

    boolean desvincular();

    /** Bot: dono do ID do Discord. */
    Optional<Long> usuarioDoDiscord(String discordId);

    /** Bot: ID do Discord de um usuario (para os avisos). */
    Optional<String> discordDo(long usuarioId);

    /**
     * Bot: troca um codigo valido pelo vinculo e devolve o usuario. Vazio se o codigo nao existe, venceu ou se o ID
     * do Discord ja esta vinculado a outra conta. O codigo e apagado ao ser usado.
     */
    Optional<Long> vincular(String codigoHash, String discordId, Instant agora);
}
