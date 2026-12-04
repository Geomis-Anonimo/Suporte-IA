package dev.api.docs.infra.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Toda consulta recebe o usuario: nenhuma le ou apaga anexo de outro. */
public interface AnexoJpaRepository extends JpaRepository<AnexoEntity, Long> {

    /** Metadados sem os bytes: o Spring Data so busca estas colunas. */
    interface AnexoView {
        Long getId();

        long getDocumentoId();

        String getNome();

        String getTipoConteudo();

        int getTamanho();

        String getSha256();

        Instant getCriadoEm();
    }

    List<AnexoView> findByUsuarioIdAndDocumentoIdOrderByNome(long usuarioId, long documentoId);

    Optional<AnexoView> findAnexoByIdAndUsuarioId(long id, long usuarioId);

    @Query("select a.dados from AnexoEntity a where a.id = :id and a.usuarioId = :usuarioId")
    Optional<byte[]> dados(long id, long usuarioId);

    boolean existsByUsuarioIdAndDocumentoIdAndNome(long usuarioId, long documentoId, String nome);

    @Modifying
    @Transactional
    @Query("delete from AnexoEntity a where a.id = :id and a.usuarioId = :usuarioId")
    int apagar(long id, long usuarioId);
}
