package dev.api.lembretes.infra.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultas do Spring Data sobre {@link LembreteEntity}. As do usuario recebem o dono; as do agendador
 * ({@link #buscarComDisparoAte}, {@link #atualizarAgenda}) sao do sistema. No Postgres, ASC deixa os nulos por ultimo.
 */
public interface LembreteJpaRepository extends JpaRepository<LembreteEntity, Long> {

    Optional<LembreteEntity> findByIdAndUsuarioId(long id, long usuarioId);

    boolean existsByIdAndUsuarioId(long id, long usuarioId);

    List<LembreteEntity> findByUsuarioIdOrderByProximaOcorrenciaAscIdAsc(long usuarioId);

    List<LembreteEntity> findByUsuarioIdAndAtivoOrderByProximaOcorrenciaAscIdAsc(long usuarioId, boolean ativo);

    /** Agendador: usa o indice parcial idx_lembrete_disparo. */
    @Query("""
            select l from LembreteEntity l
            where l.ativo = true and l.proximoDisparo is not null and l.proximoDisparo <= :limite
            order by l.proximoDisparo""")
    List<LembreteEntity> buscarComDisparoAte(Instant limite);

    /** Agendador: so a agenda (proxima ocorrencia, proximo disparo e ativo). */
    @Modifying
    @Transactional
    @Query("""
            update LembreteEntity l set l.proximaOcorrencia = :ocorrencia, l.proximoDisparo = :disparo, l.ativo = :ativo
            where l.id = :id""")
    int atualizarAgenda(long id, Instant ocorrencia, Instant disparo, boolean ativo);

    @Modifying
    @Transactional
    @Query("delete from LembreteEntity l where l.id = :id and l.usuarioId = :usuarioId")
    int apagar(long id, long usuarioId);
}
