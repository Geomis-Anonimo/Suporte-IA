package dev.api.acesso.infra.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Sessoes de login (so o hash do token). */
public interface SessaoJpaRepository extends JpaRepository<SessaoEntity, Long> {

    Optional<SessaoEntity> findByTokenHash(String tokenHash);

    List<SessaoEntity> findByUsuarioIdOrderByUltimoUsoEmDesc(long usuarioId);

    @Modifying
    @Transactional
    @Query("update SessaoEntity s set s.ultimoUsoEm = :uso, s.expiraEm = :expira where s.id = :id")
    int renovar(long id, Instant uso, Instant expira);

    @Modifying
    @Transactional
    @Query("delete from SessaoEntity s where s.id = :id and s.usuarioId = :usuarioId")
    int apagarDoUsuario(long id, long usuarioId);

    @Modifying
    @Transactional
    @Query("delete from SessaoEntity s where s.usuarioId = :usuarioId")
    int apagarTodasDoUsuario(long usuarioId);

    @Modifying
    @Transactional
    @Query("delete from SessaoEntity s where s.expiraEm < :agora or s.expiraDeVezEm < :agora")
    int apagarVencidas(Instant agora);
}
