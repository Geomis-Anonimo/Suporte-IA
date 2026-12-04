package dev.api.lembretes.infra.persistence;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Consultas do Spring Data sobre {@link LembreteEntity}. No Postgres, ASC ja deixa os nulos por ultimo. */
public interface LembreteJpaRepository extends JpaRepository<LembreteEntity, Long> {

    List<LembreteEntity> findAllByOrderByProximaOcorrenciaAscIdAsc();

    List<LembreteEntity> findByAtivoOrderByProximaOcorrenciaAscIdAsc(boolean ativo);

    /** Usa o indice parcial idx_lembrete_disparo. */
    @Query("""
            select l from LembreteEntity l
            where l.ativo = true and l.proximoDisparo is not null and l.proximoDisparo <= :limite
            order by l.proximoDisparo""")
    List<LembreteEntity> buscarComDisparoAte(Instant limite);

    @Modifying
    @Transactional
    @Query("delete from LembreteEntity l where l.id = :id")
    int apagar(long id);
}
