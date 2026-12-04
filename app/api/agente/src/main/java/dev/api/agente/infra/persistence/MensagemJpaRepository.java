package dev.api.agente.infra.persistence;

import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

/** So e usado depois de o adaptador conferir que a conversa e do usuario. */
public interface MensagemJpaRepository extends JpaRepository<MensagemEntity, Long> {

    List<MensagemEntity> findByConversaIdOrderByIdDesc(long conversaId, Limit limite);

    List<MensagemEntity> findByConversaIdAndIdLessThanOrderByIdDesc(long conversaId, long antesDeId, Limit limite);
}
