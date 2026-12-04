package dev.api.docs.infra.persistence;

import dev.api.docs.core.application.port.AnexoRepository;
import dev.api.docs.core.domain.Anexo;
import java.util.List;
import java.util.Optional;

/** Adaptador JPA (PostgreSQL) da porta {@link AnexoRepository}. */
public class JpaAnexoRepository implements AnexoRepository {
    private final AnexoJpaRepository jpa;

    public JpaAnexoRepository(AnexoJpaRepository jpa) { this.jpa = jpa; }

    @Override
    public Anexo inserir(Anexo anexo, byte[] dados) {
        return jpa.save(AnexoEntity.de(anexo, dados)).paraDominio();
    }

    @Override
    public List<Anexo> listar(long documentoId) {
        return jpa.findByDocumentoIdOrderByNome(documentoId).stream().map(JpaAnexoRepository::anexo).toList();
    }

    @Override
    public Optional<Anexo> buscar(long id) {
        return jpa.findAnexoById(id).map(JpaAnexoRepository::anexo);
    }

    @Override
    public Optional<byte[]> dados(long id) {
        return jpa.dados(id);
    }

    @Override
    public boolean existeNome(long documentoId, String nome) {
        return jpa.existsByDocumentoIdAndNome(documentoId, nome);
    }

    @Override
    public boolean remover(long id) {
        return jpa.apagar(id) > 0;
    }

    private static Anexo anexo(AnexoJpaRepository.AnexoView v) {
        return new Anexo(v.getId(), v.getDocumentoId(), v.getNome(), v.getTipoConteudo(), v.getTamanho(), v.getSha256(),
                v.getCriadoEm());
    }
}
