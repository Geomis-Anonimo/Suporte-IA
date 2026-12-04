package dev.api.tarefas.infra.persistence;

import dev.api.tarefas.core.domain.Squad;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Espelho da tabela {@code squad}. O core usa o record {@link Squad}; a conversao fica aqui. */
@Entity
@Table(name = "squad")
class SquadEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Dono (vem sempre do usuario da sessao, nunca da requisicao). */
    @Column(name = "usuario_id")
    private long usuarioId;
    private String slug;
    private String nome;
    private int ordem;
    private boolean arquivado;

    protected SquadEntity() { }

    static SquadEntity de(Squad s, long usuarioId) {
        SquadEntity e = new SquadEntity();
        e.id = s.id();
        e.usuarioId = usuarioId;
        e.slug = s.slug();
        e.nome = s.nome();
        e.ordem = s.ordem();
        e.arquivado = s.arquivado();
        return e;
    }

    Squad paraDominio() {
        return new Squad(id, slug, nome, ordem, arquivado);
    }
}
