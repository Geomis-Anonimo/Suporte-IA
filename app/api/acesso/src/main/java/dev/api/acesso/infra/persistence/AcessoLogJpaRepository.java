package dev.api.acesso.infra.persistence;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface AcessoLogJpaRepository extends JpaRepository<AcessoLogEntity, Long> {

    List<AcessoLogEntity> findByUsuarioIdOrderByQuandoDescIdDesc(long usuarioId, Limit limite);

    @Modifying
    @Transactional
    @Query("delete from AcessoLogEntity l where l.quando < :limite")
    int apagarAntesDe(Instant limite);
}
