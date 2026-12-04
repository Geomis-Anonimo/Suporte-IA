package dev.api.tarefas.infra.persistence;

import dev.api.tarefas.core.domain.StatusTarefa;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Toda consulta recebe o usuario: nenhuma le ou altera tarefa de outro. */
public interface TarefaJpaRepository extends JpaRepository<TarefaEntity, Long>, JpaSpecificationExecutor<TarefaEntity> {

    /** Uma linha da contagem do board: chave (squad ou projeto), status e quantidade. */
    interface Contagem {
        Long getChave();

        StatusTarefa getStatus();

        long getTotal();
    }

    Optional<TarefaEntity> findByIdAndUsuarioId(long id, long usuarioId);

    boolean existsByIdAndUsuarioId(long id, long usuarioId);

    List<TarefaEntity> findByIdInAndUsuarioId(Collection<Long> ids, long usuarioId);

    List<TarefaEntity> findByUsuarioIdAndSquadIdAndStatusOrderByOrdemAscIdAsc(long usuarioId, long squadId, StatusTarefa status);

    @Query("""
            select coalesce(max(t.ordem), 0) from TarefaEntity t
            where t.usuarioId = :usuarioId and t.squadId = :squadId and t.status = :status""")
    double maiorOrdem(long usuarioId, long squadId, StatusTarefa status);

    long countByUsuarioIdAndSquadId(long usuarioId, long squadId);

    long countByUsuarioIdAndProjetoId(long usuarioId, long projetoId);

    @Query("""
            select t.squadId as chave, t.status as status, count(t) as total from TarefaEntity t
            where t.usuarioId = :usuarioId group by t.squadId, t.status""")
    List<Contagem> contarPorSquad(long usuarioId);

    @Query("""
            select t.projetoId as chave, t.status as status, count(t) as total from TarefaEntity t
            where t.usuarioId = :usuarioId and t.projetoId is not null group by t.projetoId, t.status""")
    List<Contagem> contarPorProjeto(long usuarioId);

    @Modifying
    @Transactional
    @Query("delete from TarefaEntity t where t.id = :id and t.usuarioId = :usuarioId")
    int apagar(long id, long usuarioId);
}
