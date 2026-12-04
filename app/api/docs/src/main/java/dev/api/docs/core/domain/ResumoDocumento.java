package dev.api.docs.core.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Nota sem o conteudo, para listas, busca e arvore.
 *
 * @param trecho pedaco do conteudo com os termos da busca destacados em **negrito** (so na busca de texto)
 */
public record ResumoDocumento(long id, String caminho, TipoDocumento tipo, String squad, String projeto, String titulo,
                              LocalDate data, List<String> tags, String trecho, Instant atualizadoEm,
                              Instant excluidoEm) {

    public ResumoDocumento {
        tags = tags == null ? List.of() : List.copyOf(tags);
    }

    public ResumoDocumento comTrecho(String novoTrecho) {
        return new ResumoDocumento(id, caminho, tipo, squad, projeto, titulo, data, tags, novoTrecho, atualizadoEm,
                excluidoEm);
    }
}
