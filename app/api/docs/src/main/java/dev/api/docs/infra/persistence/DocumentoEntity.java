package dev.api.docs.infra.persistence;

import dev.api.docs.core.domain.Caminho;
import dev.api.docs.core.domain.Documento;
import dev.api.docs.core.domain.TipoDocumento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Espelho da tabela {@code documento} (a coluna gerada {@code busca} fica so no banco).
 * tipo, squad, projeto e data sao gravados para filtrar por indice, mas sempre saem do caminho.
 */
@Entity
@Table(name = "documento")
class DocumentoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Dono (vem sempre do usuario da sessao, nunca da requisicao). */
    @Column(name = "usuario_id")
    private long usuarioId;
    private String caminho;
    @Enumerated(EnumType.STRING)
    private TipoDocumento tipo;
    private String squad;
    private String projeto;
    private String titulo;
    private LocalDate data;
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> tags;
    @Column(name = "conteudo_md")
    private String conteudoMd;
    private int versao;
    @Column(name = "criado_em")
    private Instant criadoEm;
    @Column(name = "atualizado_em")
    private Instant atualizadoEm;
    @Column(name = "excluido_em")
    private Instant excluidoEm;

    protected DocumentoEntity() { }

    static DocumentoEntity de(Documento d, long usuarioId) {
        DocumentoEntity e = new DocumentoEntity();
        e.id = d.id();
        e.usuarioId = usuarioId;
        e.criadoEm = d.criadoEm();
        e.excluidoEm = d.excluidoEm();
        e.aplicar(d);
        return e;
    }

    /** Copia o que uma edicao muda (conteudo, caminho e o que sai dele, tags, versao, data de atualizacao). */
    void aplicar(Documento d) {
        Caminho c = d.caminho();
        caminho = c.valor();
        tipo = c.tipo();
        squad = c.squad();
        projeto = c.projeto();
        data = c.data();
        titulo = d.titulo();
        tags = d.tags();
        conteudoMd = d.conteudoMd();
        versao = d.versao();
        atualizadoEm = d.atualizadoEm();
    }

    Documento paraDominio() {
        return new Documento(id, Caminho.de(caminho), titulo, tags, conteudoMd, versao, criadoEm, atualizadoEm, excluidoEm);
    }

    int versao() { return versao; }

    long usuarioId() { return usuarioId; }
}
