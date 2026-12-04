package dev.api.acesso.core.application.port;

/** Hash de senha (bcrypt na infra). O core nao conhece o algoritmo. */
public interface CodificadorDeSenha {
    String codificar(String senha);

    boolean confere(String senha, String hash);

    /** Gasta o mesmo tempo de um confere, para e-mail inexistente nao responder mais rapido. */
    void gastarTempo(String senha);
}
