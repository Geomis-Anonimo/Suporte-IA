package dev.api.tarefas.infra.persistence;

import dev.api.tarefas.core.domain.Squad;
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

    private String slug;
    private String nome;
    private int ordem;
    private boolean arquivado;

    protected SquadEntity() { }

    static SquadEntity de(Squad s) {
        SquadEntity e = new SquadEntity();
        e.id = s.id();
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
