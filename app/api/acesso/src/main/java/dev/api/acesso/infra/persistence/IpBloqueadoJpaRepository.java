package dev.api.acesso.infra.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface IpBloqueadoJpaRepository extends JpaRepository<IpBloqueadoEntity, String> {

    List<IpBloqueadoEntity> findAllByOrderByBloqueadoEmDesc();

    @Modifying
    @Transactional
    @Query("delete from IpBloqueadoEntity i where i.ip = :ip")
    int apagar(String ip);
}
