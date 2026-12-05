package dev.api.agente.core.domain;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Configuracao do WhatsApp de um usuario: o grupo do Geomis (comandos e avisos) e as palavras-chave do filtro de
 * "importante".
 *
 * @param palavrasChave separadas por virgula; comparadas sem acento e sem maiusculas
 */
public record ConfigWhatsapp(String grupoGeomisJid, String grupoGeomisNome, String palavrasChave) {
    public static final String PALAVRAS_PADRAO = "urgente, produção, caiu, fora do ar, gmud, incidente";

    public static ConfigWhatsapp padrao() {
        return new ConfigWhatsapp(null, null, PALAVRAS_PADRAO);
    }

    public List<String> palavras() {
        if (palavrasChave == null) return List.of();
        return Arrays.stream(palavrasChave.split(",")).map(ConfigWhatsapp::normalizar).filter(p -> !p.isBlank()).toList();
    }

    /** Primeira palavra-chave presente no texto (a regra que bateu), se houver. */
    public Optional<String> palavraEm(String texto) {
        String t = normalizar(texto);
        return palavras().stream().filter(t::contains).findFirst();
    }

    static String normalizar(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).strip();
    }
}
