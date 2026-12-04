package dev.api.docs.infra.persistence;

import dev.api.docs.core.domain.VersaoDocumento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Espelho da tabela {@code documento_versao} (historico). So recebe inserts: versao antiga nunca muda. */
@Entity
@Table(name = "documento_versao")
class DocumentoVersaoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "documento_id")
    private long documentoId;
    private int versao;
    private String caminho;
    private String titulo;
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> tags;
    @Column(name = "conteudo_md")
    private String conteudoMd;
    @Column(name = "gravada_em")
    private Instant gravadaEm;

    protected DocumentoVersaoEntity() { }

    static DocumentoVersaoEntity de(long documentoId, VersaoDocumento v) {
        DocumentoVersaoEntity e = new DocumentoVersaoEntity();
        e.documentoId = documentoId;
        e.versao = v.versao();
        e.caminho = v.caminho();
        e.titulo = v.titulo();
        e.tags = v.tags();
        e.conteudoMd = v.conteudoMd();
        e.gravadaEm = v.gravadaEm();
        return e;
    }

    VersaoDocumento paraDominio() {
        return new VersaoDocumento(versao, caminho, titulo, tags, conteudoMd, gravadaEm);
    }
}
