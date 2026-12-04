package dev.api.acesso.infra.persistence;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface EscadaJpaRepository extends JpaRepository<EscadaEntity, String> {

    @Modifying
    @Transactional
    @Query("delete from EscadaEntity e where e.chave = :chave")
    int apagar(String chave);

    @Modifying
    @Transactional
    @Query("delete from EscadaEntity e where e.atualizadoEm < :limite and (e.esperaAte is null or e.esperaAte < :limite)")
    int apagarParadasAntesDe(Instant limite);
}
