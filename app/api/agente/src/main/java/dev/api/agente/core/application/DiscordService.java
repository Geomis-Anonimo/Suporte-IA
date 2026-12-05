package dev.api.agente.core.application;

import dev.api.agente.core.application.port.BotDiscord;
import dev.api.agente.core.application.port.VinculoDiscordRepository;
import dev.api.shared.core.port.RelogioPort;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Vinculo com o Discord. A PWA gera um codigo de uso unico (10 min); a pessoa manda "vincular CODIGO" por DM ao bot,
 * o que prova que aquela conta do Discord e dela. Cada ID do Discord tem poucas tentativas por hora.
 */
public class DiscordService {
    public static final Duration VALIDADE_CODIGO = Duration.ofMinutes(10);
    static final int TENTATIVAS_POR_HORA = 5;
    // sem 0/O, 1/I/L: facil de digitar no celular; 8 caracteres = ~40 bits
    private static final String ALFABETO = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int TAMANHO = 8;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    public record Estado(boolean botLigado, String nomeDoBot, boolean vinculado) { }

    public record CodigoGerado(String codigo, Instant expiraEm) { }

    private record Tentativas(int quantas, Instant desde) { }

    private final VinculoDiscordRepository vinculos;
    private final BotDiscord bot;
    private final RelogioPort relogio;
    private final Map<String, Tentativas> tentativas = new ConcurrentHashMap<>();

    public DiscordService(VinculoDiscordRepository vinculos, BotDiscord bot, RelogioPort relogio) {
        this.vinculos = vinculos;
        this.bot = bot;
        this.relogio = relogio;
    }

    public Estado estado() {
        Optional<String> nome = bot.nome();
        return new Estado(nome.isPresent(), nome.orElse(null), vinculos.discordDoUsuarioAtual().isPresent());
    }

    /** Novo codigo para o usuario da sessao (o anterior deixa de valer). */
    public CodigoGerado gerarCodigo() {
        StringBuilder codigo = new StringBuilder(TAMANHO);
        for (int i = 0; i < TAMANHO; i++) codigo.append(ALFABETO.charAt(ALEATORIO.nextInt(ALFABETO.length())));
        Instant expiraEm = relogio.agora().plus(VALIDADE_CODIGO);
        vinculos.guardarCodigo(hash(codigo.toString()), expiraEm);
        return new CodigoGerado(codigo.toString(), expiraEm);
    }

    public boolean desvincular() {
        return vinculos.desvincular();
    }

    /** Bot: tenta vincular quem escreveu. Vazio se o codigo nao vale ou se passou do limite de tentativas. */
    public Optional<Long> vincular(String discordId, String codigo) {
        Instant agora = relogio.agora();
        Instant umaHoraAtras = agora.minus(Duration.ofHours(1));
        if (tentativas.size() > 10_000) tentativas.values().removeIf(x -> x.desde().isBefore(umaHoraAtras));
        Tentativas t = tentativas.compute(discordId, (id, atual) -> atual == null || atual.desde().isBefore(umaHoraAtras)
                ? new Tentativas(1, agora) : new Tentativas(atual.quantas() + 1, atual.desde()));
        if (t.quantas() > TENTATIVAS_POR_HORA || codigo == null || codigo.length() != TAMANHO) return Optional.empty();
        Optional<Long> usuario = vinculos.vincular(hash(codigo.toUpperCase(Locale.ROOT)), discordId, agora);
        if (usuario.isPresent()) tentativas.remove(discordId);
        return usuario;
    }

    static String hash(String valor) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
