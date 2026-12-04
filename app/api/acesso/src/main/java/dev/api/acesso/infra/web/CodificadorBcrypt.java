package dev.api.acesso.infra.web;

import dev.api.acesso.core.application.port.CodificadorDeSenha;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** Senhas com bcrypt, custo 12. */
public class CodificadorBcrypt implements CodificadorDeSenha {
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(12);
    /** Hash de uma senha qualquer, so para gastar o mesmo tempo quando o e-mail nao existe. */
    private final String hashFalso = bcrypt.encode("senha-que-nao-existe-" + System.nanoTime());

    @Override
    public String codificar(String senha) { return bcrypt.encode(senha); }

    @Override
    public boolean confere(String senha, String hash) { return hash != null && bcrypt.matches(senha, hash); }

    @Override
    public void gastarTempo(String senha) { bcrypt.matches(senha, hashFalso); }
}
