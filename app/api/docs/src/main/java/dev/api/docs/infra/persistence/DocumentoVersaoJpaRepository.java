package dev.api.docs.infra.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentoVersaoJpaRepository extends JpaRepository<DocumentoVersaoEntity, Long> {

    List<DocumentoVersaoEntity> findByDocumentoIdOrderByVersaoDesc(long documentoId);

    Optional<DocumentoVersaoEntity> findByDocumentoIdAndVersao(long documentoId, int versao);
}
