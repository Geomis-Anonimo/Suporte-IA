package dev.api.tarefas.infra.persistence;

import dev.api.tarefas.core.domain.Projeto;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Espelho da tabela {@code projeto}. O core usa o record {@link Projeto}; a conversao fica aqui. */
@Entity
@Table(name = "projeto")
class ProjetoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Dono (vem sempre do usuario da sessao, nunca da requisicao). */
    @Column(name = "usuario_id")
    private long usuarioId;
    @Column(name = "squad_id")
    private long squadId;
    private String slug;
    private String nome;
    private String descricao;
    @Column(name = "contexto_md")
    private String contextoMd;
    private boolean arquivado;

    protected ProjetoEntity() { }

    static ProjetoEntity de(Projeto p, long usuarioId) {
        ProjetoEntity e = new ProjetoEntity();
        e.id = p.id();
        e.usuarioId = usuarioId;
        e.squadId = p.squadId();
        e.slug = p.slug();
        e.nome = p.nome();
        e.descricao = p.descricao();
        e.contextoMd = p.contextoMd();
        e.arquivado = p.arquivado();
        return e;
    }

    Projeto paraDominio() {
        return new Projeto(id, squadId, slug, nome, descricao, contextoMd, arquivado);
    }
}
