package dev.api.tarefas.infra.persistence;

import dev.api.tarefas.core.domain.StatusTarefa;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface TarefaJpaRepository extends JpaRepository<TarefaEntity, Long>, JpaSpecificationExecutor<TarefaEntity> {

    /** Uma linha da contagem do board: chave (squad ou projeto), status e quantidade. */
    interface Contagem {
        Long getChave();

        StatusTarefa getStatus();

        long getTotal();
    }

    List<TarefaEntity> findBySquadIdAndStatusOrderByOrdemAscIdAsc(long squadId, StatusTarefa status);

    @Query("select coalesce(max(t.ordem), 0) from TarefaEntity t where t.squadId = :squadId and t.status = :status")
    double maiorOrdem(long squadId, StatusTarefa status);

    long countBySquadId(long squadId);

    long countByProjetoId(long projetoId);

    @Query("select t.squadId as chave, t.status as status, count(t) as total from TarefaEntity t group by t.squadId, t.status")
    List<Contagem> contarPorSquad();

    @Query("""
            select t.projetoId as chave, t.status as status, count(t) as total from TarefaEntity t
            where t.projetoId is not null group by t.projetoId, t.status""")
    List<Contagem> contarPorProjeto();

    @Modifying
    @Transactional
    @Query("delete from TarefaEntity t where t.id = :id")
    int apagar(long id);
}
