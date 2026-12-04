package dev.api.docs.infra.persistence;

import dev.api.docs.core.application.port.ContatoRepository;
import dev.api.docs.core.domain.Contato;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.UsuarioAtualPort;
import java.util.List;
import java.util.Optional;

/** Adaptador JPA (PostgreSQL) da porta {@link ContatoRepository}, sempre restrito ao usuario da sessao. */
public class JpaContatoRepository implements ContatoRepository {
    private final ContatoJpaRepository jpa;
    private final UsuarioAtualPort usuario;

    public JpaContatoRepository(ContatoJpaRepository jpa, UsuarioAtualPort usuario) {
        this.jpa = jpa;
        this.usuario = usuario;
    }

    @Override
    public Contato salvar(Contato contato) {
        long dono = usuario.id();
        if (contato.id() != null && !jpa.existsByIdAndUsuarioId(contato.id(), dono))
            throw new RecursoNaoEncontradoException("Contato " + contato.id() + " nao encontrado");
        return jpa.save(ContatoEntity.de(contato, dono)).paraDominio();
    }

    @Override
    public Optional<Contato> buscarPorId(long id) {
        return jpa.findByIdAndUsuarioId(id, usuario.id()).map(ContatoEntity::paraDominio);
    }

    @Override
    public List<Contato> listar(String grupo) {
        long dono = usuario.id();
        List<ContatoEntity> lista = grupo == null
                ? jpa.findByUsuarioIdOrderByGrupoAscNomeAsc(dono)
                : jpa.findByUsuarioIdAndGrupoOrderByNomeAsc(dono, grupo);
        return lista.stream().map(ContatoEntity::paraDominio).toList();
    }

    @Override
    public boolean existeEmail(String grupo, String email, Long ignorarId) {
        return jpa.existeEmail(usuario.id(), grupo, email, ignorarId);
    }

    @Override
    public boolean remover(long id) {
        return jpa.apagar(id, usuario.id()) > 0;
    }
}
