package dev.api.tarefas.infra.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface ProjetoJpaRepository extends JpaRepository<ProjetoEntity, Long> {

    Optional<ProjetoEntity> findBySquadIdAndSlug(long squadId, String slug);

    /** @param squadId null = todos os squads. Nome sem diferenciar maiusculas (antes: COLLATE NOCASE). */
    @Query("""
            select p from ProjetoEntity p
            where (:squadId is null or p.squadId = :squadId)
              and (:incluirArquivados = true or p.arquivado = false)
            order by lower(p.nome), p.id""")
    List<ProjetoEntity> listar(Long squadId, boolean incluirArquivados);

    long countBySquadId(long squadId);

    @Modifying
    @Transactional
    @Query("delete from ProjetoEntity p where p.id = :id")
    int apagar(long id);
}
