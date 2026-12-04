package dev.api.acesso.infra.persistence;

import dev.api.acesso.core.domain.Finalidade;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface CodigoJpaRepository extends JpaRepository<CodigoEntity, Long> {

    Optional<CodigoEntity> findByDesafioHash(String desafioHash);

    long countByUsuarioIdAndCriadoEmAfter(long usuarioId, Instant desde);

    @Modifying
    @Transactional
    @Query("update CodigoEntity c set c.usadoEm = :agora where c.id = :id and c.usadoEm is null")
    int marcarUsado(long id, Instant agora);

    @Modifying
    @Transactional
    @Query("update CodigoEntity c set c.tentativas = c.tentativas + 1 where c.id = :id")
    int somarTentativa(long id);

    @Modifying
    @Transactional
    @Query("""
            update CodigoEntity c set c.usadoEm = :agora
            where c.usuarioId = :usuarioId and c.finalidade = :finalidade and c.usadoEm is null""")
    int invalidarAbertos(long usuarioId, Finalidade finalidade, Instant agora);

    @Modifying
    @Transactional
    @Query("delete from CodigoEntity c where c.expiraEm < :limite")
    int apagarExpiradosAntesDe(Instant limite);
}
