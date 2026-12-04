package dev.api.acesso.core.domain;

import java.time.Instant;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Conta de acesso. Cada usuario tem um ecossistema proprio (tarefas, lembretes, notas...), isolado pelo id.
 *
 * @param senhaHash        bcrypt; nulo ate o primeiro acesso (a senha nunca passa pelo admin nem pelo .env)
 * @param usaChaveDoAdmin  usa a chave de IA do admin (com limites definidos por ele) em vez de uma propria
 * @param excluidoEm       exclusao logica: a conta para de entrar, mas os dados continuam guardados
 */
public record Usuario(Long id, String nome, String email, String senhaHash, Papel papel, boolean ativo,
                      boolean usaChaveDoAdmin, Instant criadoEm, Instant ultimoAcessoEm, Instant excluidoEm) {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    public Usuario {
        if (nome == null || nome.isBlank()) throw new IllegalArgumentException("nome e obrigatorio");
        nome = nome.strip();
        if (nome.length() > 150) throw new IllegalArgumentException("nome passa de 150 caracteres");
        email = normalizarEmail(email);
        if (papel == null) throw new IllegalArgumentException("papel e obrigatorio");
    }

    public static String normalizarEmail(String email) {
        String e = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (e.length() > 254 || !EMAIL.matcher(e).matches()) throw new IllegalArgumentException("email invalido");
        return e;
    }

    /** Pode entrar: ativo, nao excluido e com senha definida. */
    public boolean podeEntrar() {
        return ativo && excluidoEm == null && senhaHash != null;
    }

    public boolean admin() {
        return papel == Papel.ADMIN;
    }

    public Usuario comSenha(String novoHash) {
        return new Usuario(id, nome, email, novoHash, papel, ativo, usaChaveDoAdmin, criadoEm, ultimoAcessoEm, excluidoEm);
    }

    public Usuario comUltimoAcesso(Instant quando) {
        return new Usuario(id, nome, email, senhaHash, papel, ativo, usaChaveDoAdmin, criadoEm, quando, excluidoEm);
    }

    public Usuario comDados(String novoNome, Papel novoPapel, boolean novoAtivo, boolean novaChaveDoAdmin) {
        return new Usuario(id, novoNome, email, senhaHash, novoPapel, novoAtivo, novaChaveDoAdmin, criadoEm, ultimoAcessoEm,
                excluidoEm);
    }

    public Usuario excluido(Instant quando) {
        return new Usuario(id, nome, email, senhaHash, papel, false, usaChaveDoAdmin, criadoEm, ultimoAcessoEm, quando);
    }
}
