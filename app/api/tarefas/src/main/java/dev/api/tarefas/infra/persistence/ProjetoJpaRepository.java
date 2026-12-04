package dev.api.tarefas.infra.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Toda consulta recebe o usuario: nenhuma le ou altera projeto de outro. */
public interface ProjetoJpaRepository extends JpaRepository<ProjetoEntity, Long> {

    Optional<ProjetoEntity> findByIdAndUsuarioId(long id, long usuarioId);

    boolean existsByIdAndUsuarioId(long id, long usuarioId);

    Optional<ProjetoEntity> findByUsuarioIdAndSquadIdAndSlug(long usuarioId, long squadId, String slug);

    /** @param squadId null = todos os squads do usuario. Nome sem diferenciar maiusculas. */
    @Query("""
            select p from ProjetoEntity p
            where p.usuarioId = :usuarioId
              and (:squadId is null or p.squadId = :squadId)
              and (:incluirArquivados = true or p.arquivado = false)
            order by lower(p.nome), p.id""")
    List<ProjetoEntity> listar(long usuarioId, Long squadId, boolean incluirArquivados);

    long countByUsuarioIdAndSquadId(long usuarioId, long squadId);

    @Modifying
    @Transactional
    @Query("delete from ProjetoEntity p where p.id = :id and p.usuarioId = :usuarioId")
    int apagar(long id, long usuarioId);
}
