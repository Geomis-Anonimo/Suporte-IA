package dev.api.docs.core.domain;

import java.time.Instant;
import java.util.List;

/** Uma versao anterior de uma nota, guardada no historico a cada edicao. */
public record VersaoDocumento(int versao, String caminho, String titulo, List<String> tags, String conteudoMd,
                              Instant gravadaEm) {

    public VersaoDocumento {
        tags = tags == null ? List.of() : List.copyOf(tags);
    }

    /** Foto da nota como ela esta agora, para ir ao historico antes de ser editada. */
    public static VersaoDocumento de(Documento d) {
        return new VersaoDocumento(d.versao(), d.caminho().valor(), d.titulo(), d.tags(), d.conteudoMd(), d.atualizadoEm());
    }
}
