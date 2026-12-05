package dev.api.agente.infra.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Toda consulta recebe o usuario. */
public interface MonitoradoJpaRepository extends JpaRepository<MonitoradoEntity, Long> {

    List<MonitoradoEntity> findByUsuarioIdOrderByNomeAsc(long usuarioId);

    Optional<MonitoradoEntity> findByIdAndUsuarioId(long id, long usuarioId);

    boolean existsByIdAndUsuarioId(long id, long usuarioId);

    Optional<MonitoradoEntity> findByUsuarioIdAndJidAndAtivoTrue(long usuarioId, String jid);

    @Modifying
    @Transactional
    @Query("delete from MonitoradoEntity m where m.id = :id and m.usuarioId = :usuarioId")
    int apagar(long id, long usuarioId);
}
