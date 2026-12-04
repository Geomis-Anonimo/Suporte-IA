package dev.api.docs.infra.persistence;

import dev.api.docs.core.domain.Contato;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Espelho da tabela {@code contato}. */
@Entity
@Table(name = "contato")
class ContatoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String grupo;
    private String nome;
    private String email;
    private String obs;

    protected ContatoEntity() { }

    static ContatoEntity de(Contato c) {
        ContatoEntity e = new ContatoEntity();
        e.id = c.id();
        e.grupo = c.grupo();
        e.nome = c.nome();
        e.email = c.email();
        e.obs = c.obs();
        return e;
    }

    Contato paraDominio() {
        return new Contato(id, grupo, nome, email, obs);
    }
}
