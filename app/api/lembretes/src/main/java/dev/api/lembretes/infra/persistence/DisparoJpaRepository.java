package dev.api.lembretes.infra.persistence;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface DisparoJpaRepository extends JpaRepository<DisparoEntity, Long> {

    /** Grava o disparo; se a ocorrencia ja existe (UNIQUE lembrete_id + ocorrencia), nao faz nada e devolve 0. */
    @Modifying
    @Transactional
    @Query(nativeQuery = true, value = """
            INSERT INTO disparo (lembrete_id, ocorrencia, enviado_em, status, detalhe)
            VALUES (:lembreteId, :ocorrencia, :enviadoEm, :status, :detalhe)
            ON CONFLICT (lembrete_id, ocorrencia) DO NOTHING""")
    int registrar(long lembreteId, Instant ocorrencia, Instant enviadoEm, String status, String detalhe);
}
