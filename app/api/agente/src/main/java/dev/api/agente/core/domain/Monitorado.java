package dev.api.agente.core.domain;

import java.time.Instant;
import java.util.regex.Pattern;

/**
 * Grupo ou contato do WhatsApp que o usuario pediu para monitorar. O padrao e nada monitorado: mensagem de quem nao
 * esta aqui (ou esta inativo) e descartada na entrada.
 *
 * @param modo TODAS (toda mensagem gera alerta) ou IMPORTANTES (so as que batem com as palavras-chave)
 */
public record Monitorado(Long id, String jid, String nome, Tipo tipo, Modo modo, boolean ativo, Instant criadoEm) {

    public enum Tipo { GRUPO, CONTATO }

    public enum Modo { TODAS, IMPORTANTES }

    /** Grupo (...@g.us), contato (...@s.whatsapp.net) ou id anonimo (...@lid). */
    private static final Pattern JID = Pattern.compile("^[0-9-]{5,40}@(g\\.us|s\\.whatsapp\\.net|lid)$");

    public Monitorado {
        if (jid == null || !JID.matcher(jid).matches()) throw new IllegalArgumentException("jid invalido");
        if (nome == null || nome.isBlank()) throw new IllegalArgumentException("nome e obrigatorio");
        nome = nome.strip();
        if (nome.length() > 100) throw new IllegalArgumentException("nome passa de 100 caracteres");
        if (tipo == null) tipo = jid.endsWith("@g.us") ? Tipo.GRUPO : Tipo.CONTATO;
        if (modo == null) modo = Modo.IMPORTANTES;
    }

    public static boolean jidValido(String jid) {
        return jid != null && JID.matcher(jid).matches();
    }

    public static boolean grupo(String jid) {
        return jidValido(jid) && jid.endsWith("@g.us");
    }
}
