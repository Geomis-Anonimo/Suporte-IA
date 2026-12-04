package dev.api.acesso.infra.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Aparelhos confiaveis (so o hash do token). */
public interface AparelhoJpaRepository extends JpaRepository<AparelhoEntity, Long> {

    Optional<AparelhoEntity> findByTokenHash(String tokenHash);

    List<AparelhoEntity> findByUsuarioIdOrderByCriadoEmDesc(long usuarioId);

    @Modifying
    @Transactional
    @Query("update AparelhoEntity a set a.ultimoUsoEm = :quando where a.id = :id")
    int marcarUso(long id, Instant quando);

    @Modifying
    @Transactional
    @Query("delete from AparelhoEntity a where a.id = :id and a.usuarioId = :usuarioId")
    int apagarDoUsuario(long id, long usuarioId);

    @Modifying
    @Transactional
    @Query("delete from AparelhoEntity a where a.usuarioId = :usuarioId")
    int apagarTodosDoUsuario(long usuarioId);

    @Modifying
    @Transactional
    @Query("delete from AparelhoEntity a where a.expiraEm < :agora")
    int apagarVencidos(Instant agora);
}
