package dev.api.tarefas.infra.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Toda consulta recebe o usuario: nenhuma le ou altera squad de outro. */
public interface SquadJpaRepository extends JpaRepository<SquadEntity, Long> {

    Optional<SquadEntity> findByIdAndUsuarioId(long id, long usuarioId);

    boolean existsByIdAndUsuarioId(long id, long usuarioId);

    Optional<SquadEntity> findByUsuarioIdAndSlug(long usuarioId, String slug);

    @Query("""
            select s from SquadEntity s
            where s.usuarioId = :usuarioId and (:incluirArquivados = true or s.arquivado = false)
            order by s.ordem, s.nome""")
    List<SquadEntity> listar(long usuarioId, boolean incluirArquivados);

    @Query("select coalesce(max(s.ordem), 0) + 1 from SquadEntity s where s.usuarioId = :usuarioId")
    int proximaOrdem(long usuarioId);

    @Modifying
    @Transactional
    @Query("delete from SquadEntity s where s.id = :id and s.usuarioId = :usuarioId")
    int apagar(long id, long usuarioId);
}
