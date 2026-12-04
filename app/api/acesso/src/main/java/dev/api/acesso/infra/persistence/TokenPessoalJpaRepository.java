package dev.api.acesso.infra.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Tokens pessoais de acesso (so o hash). */
public interface TokenPessoalJpaRepository extends JpaRepository<TokenPessoalEntity, Long> {

    Optional<TokenPessoalEntity> findByTokenHash(String tokenHash);

    List<TokenPessoalEntity> findByUsuarioIdOrderByCriadoEmDesc(long usuarioId);

    @Modifying
    @Transactional
    @Query("update TokenPessoalEntity t set t.ultimoUsoEm = :quando where t.id = :id")
    int marcarUso(long id, Instant quando);

    @Modifying
    @Transactional
    @Query("""
            update TokenPessoalEntity t set t.revogadoEm = :quando
            where t.id = :id and t.usuarioId = :usuarioId and t.revogadoEm is null""")
    int revogarDoUsuario(long id, long usuarioId, Instant quando);

    @Modifying
    @Transactional
    @Query("update TokenPessoalEntity t set t.revogadoEm = :quando where t.usuarioId = :usuarioId and t.revogadoEm is null")
    int revogarTodosDoUsuario(long usuarioId, Instant quando);
}
