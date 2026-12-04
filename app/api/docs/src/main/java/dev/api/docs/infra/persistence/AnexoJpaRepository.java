package dev.api.docs.infra.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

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

    List<AnexoView> findByDocumentoIdOrderByNome(long documentoId);

    Optional<AnexoView> findAnexoById(long id);

    @Query("select a.dados from AnexoEntity a where a.id = :id")
    Optional<byte[]> dados(long id);

    boolean existsByDocumentoIdAndNome(long documentoId, String nome);

    @Modifying
    @Transactional
    @Query("delete from AnexoEntity a where a.id = :id")
    int apagar(long id);
}
