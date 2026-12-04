package dev.api.lembretes.infra.persistence;

import dev.api.lembretes.core.application.port.DisparoRepository;
import dev.api.lembretes.core.domain.StatusDisparo;
import java.time.Instant;

/** Adaptador JPA (PostgreSQL) da porta {@link DisparoRepository}. */
public class JpaDisparoRepository implements DisparoRepository {
    private final DisparoJpaRepository jpa;

    public JpaDisparoRepository(DisparoJpaRepository jpa) { this.jpa = jpa; }

    @Override
    public boolean registrar(long lembreteId, Instant ocorrencia, Instant enviadoEm, StatusDisparo status, String detalhe) {
        return jpa.registrar(lembreteId, ocorrencia, enviadoEm, status.name(), detalhe) > 0;
    }
}
