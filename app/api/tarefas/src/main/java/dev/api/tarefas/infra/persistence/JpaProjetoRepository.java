package dev.api.tarefas.infra.persistence;

import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.UsuarioAtualPort;
import dev.api.tarefas.core.application.port.ProjetoRepository;
import dev.api.tarefas.core.domain.Projeto;
import java.util.List;
import java.util.Optional;

/** Adaptador JPA (PostgreSQL) da porta {@link ProjetoRepository}, sempre restrito ao usuario da sessao. */
public class JpaProjetoRepository implements ProjetoRepository {
    private final ProjetoJpaRepository jpa;
    private final UsuarioAtualPort usuario;

    public JpaProjetoRepository(ProjetoJpaRepository jpa, UsuarioAtualPort usuario) {
        this.jpa = jpa;
        this.usuario = usuario;
    }

    @Override
    public Projeto salvar(Projeto projeto) {
        long dono = usuario.id();
        if (projeto.id() != null && !jpa.existsByIdAndUsuarioId(projeto.id(), dono))
            throw new RecursoNaoEncontradoException("Projeto " + projeto.id() + " nao encontrado");
        return jpa.save(ProjetoEntity.de(projeto, dono)).paraDominio();
    }

    @Override
    public Optional<Projeto> buscarPorId(long id) {
        return jpa.findByIdAndUsuarioId(id, usuario.id()).map(ProjetoEntity::paraDominio);
    }

    @Override
    public Optional<Projeto> buscarPorSlug(long squadId, String slug) {
        return jpa.findByUsuarioIdAndSquadIdAndSlug(usuario.id(), squadId, slug).map(ProjetoEntity::paraDominio);
    }

    @Override
    public List<Projeto> listar(Long squadId, boolean incluirArquivados) {
        return jpa.listar(usuario.id(), squadId, incluirArquivados).stream().map(ProjetoEntity::paraDominio).toList();
    }

    @Override
    public int contarPorSquad(long squadId) {
        return Math.toIntExact(jpa.countByUsuarioIdAndSquadId(usuario.id(), squadId));
    }

    @Override
    public boolean remover(long id) {
        return jpa.apagar(id, usuario.id()) > 0;
    }
}
