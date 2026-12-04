package dev.api.docs.core.domain;

import java.time.Instant;
import java.util.regex.Pattern;

/**
 * Metadados de um arquivo anexado a uma nota (os bytes ficam a parte, so no download).
 *
 * @param nome nome simples do arquivo (sem pastas), ex.: {@code 2026-12-04-resumo.pdf}
 */
public record Anexo(Long id, long documentoId, String nome, String tipoConteudo, int tamanho, String sha256,
                    Instant criadoEm) {

    public static final int MAX_BYTES = 15 * 1024 * 1024;
    private static final Pattern NOME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,149}");

    /** Nome simples e seguro: sem pastas, sem comecar por '.', ate 150 caracteres. */
    public static String validarNome(String nome) {
        if (nome == null || !NOME.matcher(nome).matches())
            throw new IllegalArgumentException("nome de anexo invalido: use letras, numeros, '.', '_' e '-' (ate 150)");
        return nome;
    }
}
