package dev.api.lembretes.infra.persistence;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Espelho da tabela {@code disparo}. A gravacao e feita por {@link DisparoJpaRepository#registrar}
 * (INSERT ... ON CONFLICT DO NOTHING); a entidade so existe para o Spring Data e a validacao do schema.
 */
@Entity
@Table(name = "disparo")
class DisparoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    protected DisparoEntity() { }
}
