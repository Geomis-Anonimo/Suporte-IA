package dev.api.docs.core.domain;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Contato de um time, usado para convites de reuniao.
 *
 * @param grupo time ou area (ex.: guardian, devops), em minusculas
 */
public record Contato(Long id, String grupo, String nome, String email, String obs) {

    private static final Pattern GRUPO = Pattern.compile("[a-z0-9_-]{1,50}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    public Contato {
        grupo = grupo == null ? null : grupo.strip().toLowerCase(Locale.ROOT);
        if (grupo == null || !GRUPO.matcher(grupo).matches())
            throw new IllegalArgumentException("grupo invalido: minusculas, numeros, '-' e '_' (ate 50)");
        if (nome == null || nome.isBlank()) throw new IllegalArgumentException("nome e obrigatorio");
        nome = nome.strip();
        if (nome.length() > 150) throw new IllegalArgumentException("nome passa de 150 caracteres");
        email = email == null ? null : email.strip();
        if (email == null || email.length() > 254 || !EMAIL.matcher(email).matches())
            throw new IllegalArgumentException("email invalido");
        obs = obs == null || obs.isBlank() ? null : obs.strip();
        if (obs != null && obs.length() > 500) throw new IllegalArgumentException("obs passa de 500 caracteres");
    }

    public Contato comId(long novoId) {
        return new Contato(novoId, grupo, nome, email, obs);
    }
}
