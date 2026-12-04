package dev.api.acesso.core.domain;

/** Regras da senha: de 12 a 128 caracteres (frase longa e melhor que senha curta "complexa"). */
public final class PoliticaDeSenha {
    public static final int MINIMO = 12;
    public static final int MAXIMO = 128;

    private PoliticaDeSenha() { }

    public static void validar(String senha) {
        if (senha == null || senha.length() < MINIMO)
            throw new IllegalArgumentException("a senha precisa ter pelo menos " + MINIMO + " caracteres");
        if (senha.length() > MAXIMO) throw new IllegalArgumentException("a senha passa de " + MAXIMO + " caracteres");
        if (senha.isBlank()) throw new IllegalArgumentException("a senha nao pode ser so espacos");
    }
}
