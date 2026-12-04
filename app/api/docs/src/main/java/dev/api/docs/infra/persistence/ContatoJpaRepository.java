package dev.api.docs.infra.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface ContatoJpaRepository extends JpaRepository<ContatoEntity, Long> {

    List<ContatoEntity> findAllByOrderByGrupoAscNomeAsc();

    List<ContatoEntity> findByGrupoOrderByNomeAsc(String grupo);

    @Query("""
            select count(c) > 0 from ContatoEntity c
            where c.grupo = :grupo and lower(c.email) = lower(:email) and (:ignorarId is null or c.id <> :ignorarId)""")
    boolean existeEmail(String grupo, String email, Long ignorarId);

    @Modifying
    @Transactional
    @Query("delete from ContatoEntity c where c.id = :id")
    int apagar(long id);
}
