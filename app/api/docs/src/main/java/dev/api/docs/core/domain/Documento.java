package dev.api.docs.core.domain;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Nota de projeto (ata, daily, README...), em Markdown.
 *
 * @param titulo      sempre deduzido do conteudo: o 1o "# titulo"; sem ele, o nome do arquivo
 * @param versao      comeca em 1 e sobe a cada edicao (protege contra sobrescrever edicao alheia)
 * @param excluidoEm  preenchido quando esta na lixeira (exclusao e sempre logica)
 */
public record Documento(
        Long id,
        Caminho caminho,
        String titulo,
        List<String> tags,
        String conteudoMd,
        int versao,
        Instant criadoEm,
        Instant atualizadoEm,
        Instant excluidoEm) {

    public static final int MAX_BYTES = 1024 * 1024;
    public static final int MAX_TITULO = 300;
    public static final int MAX_TAG = 30;

    public Documento {
        if (caminho == null) throw new IllegalArgumentException("caminho e obrigatorio");
        if (conteudoMd == null) throw new IllegalArgumentException("conteudoMd e obrigatorio");
        if (conteudoMd.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES)
            throw new IllegalArgumentException("conteudoMd passa de 1 MB");
        tags = normalizarTags(tags);
    }

    /** Nota nova (versao 1). {@code quando} e a data de criacao (o importador usa a data do arquivo). */
    public static Documento nova(Caminho caminho, String conteudoMd, List<String> tags, Instant quando) {
        return new Documento(null, caminho, tituloDe(conteudoMd, caminho), tags, conteudoMd, 1, quando, quando, null);
    }

    /** Mesma nota com conteudo novo: versao + 1. */
    public Documento editada(Caminho novoCaminho, String novoConteudo, List<String> novasTags, Instant agora) {
        return new Documento(id, novoCaminho, tituloDe(novoConteudo, novoCaminho), novasTags, novoConteudo, versao + 1,
                criadoEm, agora, excluidoEm);
    }

    public boolean naLixeira() {
        return excluidoEm != null;
    }

    /** O 1o cabecalho "# " do Markdown; sem ele, o nome do arquivo. Limitado a 300 caracteres. */
    static String tituloDe(String conteudoMd, Caminho caminho) {
        for (String linha : conteudoMd.split("\n")) {
            String l = linha.replace("﻿", "").strip();
            if (l.startsWith("# ") && !l.substring(2).isBlank()) {
                String titulo = l.substring(2).strip();
                return titulo.length() > MAX_TITULO ? titulo.substring(0, MAX_TITULO) : titulo;
            }
        }
        return caminho.nomeSemExtensao();
    }

    /** Minusculas, sem espacos nas pontas, sem repetidas; cada uma ate 30 caracteres e sem espacos internos. */
    static List<String> normalizarTags(List<String> tags) {
        if (tags == null) return List.of();
        List<String> saida = new ArrayList<>();
        for (String t : tags) {
            if (t == null || t.isBlank()) continue;
            String tag = t.strip().toLowerCase(Locale.ROOT);
            if (tag.length() > MAX_TAG) throw new IllegalArgumentException("tag passa de " + MAX_TAG + " caracteres: " + tag);
            if (tag.chars().anyMatch(Character::isWhitespace))
                throw new IllegalArgumentException("tag nao pode ter espacos: " + tag);
            if (!saida.contains(tag)) saida.add(tag);
        }
        return List.copyOf(saida);
    }
}
