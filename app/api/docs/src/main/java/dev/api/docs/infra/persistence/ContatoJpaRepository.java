package dev.api.docs.infra.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Toda consulta recebe o usuario: nenhuma le ou altera contato de outro. */
public interface ContatoJpaRepository extends JpaRepository<ContatoEntity, Long> {

    Optional<ContatoEntity> findByIdAndUsuarioId(long id, long usuarioId);

    boolean existsByIdAndUsuarioId(long id, long usuarioId);

    List<ContatoEntity> findByUsuarioIdOrderByGrupoAscNomeAsc(long usuarioId);

    List<ContatoEntity> findByUsuarioIdAndGrupoOrderByNomeAsc(long usuarioId, String grupo);

    @Query("""
            select count(c) > 0 from ContatoEntity c
            where c.usuarioId = :usuarioId and c.grupo = :grupo and lower(c.email) = lower(:email)
              and (:ignorarId is null or c.id <> :ignorarId)""")
    boolean existeEmail(long usuarioId, String grupo, String email, Long ignorarId);

    @Modifying
    @Transactional
    @Query("delete from ContatoEntity c where c.id = :id and c.usuarioId = :usuarioId")
    int apagar(long id, long usuarioId);
}
