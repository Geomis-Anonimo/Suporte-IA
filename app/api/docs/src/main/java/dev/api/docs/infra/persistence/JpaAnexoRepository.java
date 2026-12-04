package dev.api.docs.infra.persistence;

import dev.api.docs.core.application.port.AnexoRepository;
import dev.api.docs.core.domain.Anexo;
import dev.api.shared.core.port.UsuarioAtualPort;
import java.util.List;
import java.util.Optional;

/** Adaptador JPA (PostgreSQL) da porta {@link AnexoRepository}, sempre restrito ao usuario da sessao. */
public class JpaAnexoRepository implements AnexoRepository {
    private final AnexoJpaRepository jpa;
    private final UsuarioAtualPort usuario;

    public JpaAnexoRepository(AnexoJpaRepository jpa, UsuarioAtualPort usuario) {
        this.jpa = jpa;
        this.usuario = usuario;
    }

    @Override
    public Anexo inserir(Anexo anexo, byte[] dados) {
        return jpa.save(AnexoEntity.de(anexo, dados, usuario.id())).paraDominio();
    }

    @Override
    public List<Anexo> listar(long documentoId) {
        return jpa.findByUsuarioIdAndDocumentoIdOrderByNome(usuario.id(), documentoId).stream().map(JpaAnexoRepository::anexo).toList();
    }

    @Override
    public Optional<Anexo> buscar(long id) {
        return jpa.findAnexoByIdAndUsuarioId(id, usuario.id()).map(JpaAnexoRepository::anexo);
    }

    @Override
    public Optional<byte[]> dados(long id) {
        return jpa.dados(id, usuario.id());
    }

    @Override
    public boolean existeNome(long documentoId, String nome) {
        return jpa.existsByUsuarioIdAndDocumentoIdAndNome(usuario.id(), documentoId, nome);
    }

    @Override
    public boolean remover(long id) {
        return jpa.apagar(id, usuario.id()) > 0;
    }

    private static Anexo anexo(AnexoJpaRepository.AnexoView v) {
        return new Anexo(v.getId(), v.getDocumentoId(), v.getNome(), v.getTipoConteudo(), v.getTamanho(), v.getSha256(),
                v.getCriadoEm());
    }
}
