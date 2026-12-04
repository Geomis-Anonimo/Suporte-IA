package dev.api.acesso.infra.persistence;

import dev.api.acesso.core.domain.Papel;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface UsuarioJpaRepository extends JpaRepository<UsuarioEntity, Long> {

    @Query("select u from UsuarioEntity u where lower(u.email) = lower(:email)")
    Optional<UsuarioEntity> buscarPorEmail(String email);

    List<UsuarioEntity> findAllByOrderByNomeAsc();

    @Query("select count(u) from UsuarioEntity u where u.papel = :papel and u.ativo = true and u.excluidoEm is null")
    long contarAtivos(Papel papel);

    /** Insere com id fixo (ADMIN inicial) e acerta a sequencia para os proximos. */
    @Modifying
    @Transactional
    @Query(nativeQuery = true, value = """
            INSERT INTO usuario (id, nome, email, papel, ativo, usa_chave_do_admin, criado_em)
            VALUES (:id, :nome, :email, :papel, true, false, :criadoEm)""")
    void inserirComId(long id, String nome, String email, String papel, Instant criadoEm);

    @Transactional
    @Query(nativeQuery = true, value = "SELECT setval(pg_get_serial_sequence('usuario', 'id'), (SELECT max(id) FROM usuario))")
    long acertarSequencia();
}
