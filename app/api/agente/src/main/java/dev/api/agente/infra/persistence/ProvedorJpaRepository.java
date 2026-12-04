package dev.api.agente.infra.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Toda consulta recebe o usuario: nenhuma le ou altera provedor, chave, uso ou config de outro. */
public interface ProvedorJpaRepository extends JpaRepository<ProvedorEntity, Long> {

    Optional<ProvedorEntity> findByIdAndUsuarioId(long id, long usuarioId);

    boolean existsByIdAndUsuarioId(long id, long usuarioId);

    List<ProvedorEntity> findByUsuarioIdOrderByNomeAsc(long usuarioId);

    @Query("""
            select count(p) > 0 from ProvedorEntity p
            where p.usuarioId = :usuarioId and lower(p.nome) = lower(:nome) and (:ignorarId is null or p.id <> :ignorarId)""")
    boolean existeNome(long usuarioId, String nome, Long ignorarId);

    @Modifying
    @Transactional
    @Query("delete from ProvedorEntity p where p.id = :id and p.usuarioId = :usuarioId")
    int apagar(long id, long usuarioId);

    @Query(nativeQuery = true, value = "SELECT chave_cifrada FROM provedor_ia WHERE id = :id AND usuario_id = :usuarioId")
    Optional<byte[]> chaveCifrada(long id, long usuarioId);

    @Query(nativeQuery = true, value = "SELECT chave_cifrada FROM provedor_ia WHERE usuario_id = :usuarioId AND chave_cifrada IS NOT NULL")
    List<byte[]> todasAsChaves(long usuarioId);

    @Modifying
    @Transactional
    @Query(nativeQuery = true, value = """
            UPDATE provedor_ia SET chave_cifrada = :cifrada, chave_final = :chaveFinal, ultimo_teste_em = NULL,
                   ultimo_teste_ok = NULL
            WHERE id = :id AND usuario_id = :usuarioId""")
    int gravarChave(long id, long usuarioId, byte[] cifrada, String chaveFinal);

    @Modifying
    @Transactional
    @Query(nativeQuery = true, value = """
            UPDATE provedor_ia SET ultimo_teste_em = :quando, ultimo_teste_ok = :ok WHERE id = :id AND usuario_id = :usuarioId""")
    int registrarTeste(long id, long usuarioId, boolean ok, Instant quando);

    @Query(nativeQuery = true, value = "SELECT provedor_ativo_id FROM agente_config WHERE usuario_id = :usuarioId")
    Optional<Long> ativo(long usuarioId);

    @Modifying
    @Transactional
    @Query(nativeQuery = true, value = """
            INSERT INTO agente_config (usuario_id, provedor_ativo_id, atualizado_em) VALUES (:usuarioId, :provedorId, :quando)
            ON CONFLICT (usuario_id) DO UPDATE SET provedor_ativo_id = :provedorId, atualizado_em = :quando""")
    int definirAtivo(long usuarioId, Long provedorId, Instant quando);

    @Query(nativeQuery = true, value = """
            SELECT coalesce(max(chamadas), 0) FROM uso_ia WHERE usuario_id = :usuarioId AND provedor_id = :provedorId AND dia = :dia""")
    int chamadas(long usuarioId, long provedorId, LocalDate dia);

    @Modifying
    @Transactional
    @Query(nativeQuery = true, value = """
            INSERT INTO uso_ia (usuario_id, provedor_id, dia, chamadas) VALUES (:usuarioId, :provedorId, :dia, 1)
            ON CONFLICT (usuario_id, provedor_id, dia) DO UPDATE SET chamadas = uso_ia.chamadas + 1""")
    int registrarChamada(long usuarioId, long provedorId, LocalDate dia);

    @Modifying
    @Transactional
    @Query(nativeQuery = true, value = """
            INSERT INTO mascaramento (usuario_id, tipo, quantidade, quando) VALUES (:usuarioId, :tipo, :quantidade, :quando)""")
    int registrarMascaramento(long usuarioId, String tipo, int quantidade, Instant quando);

    /** Limpeza do sistema (todos os usuarios): auditoria do proxy mais antiga que {@code limite}. */
    @Modifying
    @Transactional
    @Query(nativeQuery = true, value = "DELETE FROM mascaramento WHERE quando < :limite")
    int apagarMascaramentoAntesDe(Instant limite);
}
