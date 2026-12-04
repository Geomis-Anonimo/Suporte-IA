package dev.api.agente.infra.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Toda consulta de conversa recebe o usuario; mensagens so sao lidas depois de conferir o dono da conversa. */
public interface ConversaJpaRepository extends JpaRepository<ConversaEntity, Long> {

    Optional<ConversaEntity> findByIdAndUsuarioId(long id, long usuarioId);

    boolean existsByIdAndUsuarioId(long id, long usuarioId);

    List<ConversaEntity> findByUsuarioIdOrderByAtualizadaEmDesc(long usuarioId, Limit limite);

    @Modifying
    @Transactional
    @Query("update ConversaEntity c set c.titulo = :titulo where c.id = :id and c.usuarioId = :usuarioId")
    int definirTitulo(long id, long usuarioId, String titulo);

    @Modifying
    @Transactional
    @Query("update ConversaEntity c set c.atualizadaEm = :quando where c.id = :id and c.usuarioId = :usuarioId")
    int tocar(long id, long usuarioId, Instant quando);

    /** Limpeza do sistema (todos os usuarios): conversas sem uso desde antes de {@code limite}. */
    @Modifying
    @Transactional
    @Query("delete from ConversaEntity c where c.atualizadaEm < :limite")
    int apagarParadasAntesDe(Instant limite);
}
