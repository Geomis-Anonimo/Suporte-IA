package dev.api.tarefas.infra.persistence;

import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.UsuarioAtualPort;
import dev.api.tarefas.core.application.port.SquadRepository;
import dev.api.tarefas.core.domain.Squad;
import java.util.List;
import java.util.Optional;

/** Adaptador JPA (PostgreSQL) da porta {@link SquadRepository}, sempre restrito ao usuario da sessao. */
public class JpaSquadRepository implements SquadRepository {
    private final SquadJpaRepository jpa;
    private final UsuarioAtualPort usuario;

    public JpaSquadRepository(SquadJpaRepository jpa, UsuarioAtualPort usuario) {
        this.jpa = jpa;
        this.usuario = usuario;
    }

    @Override
    public Squad salvar(Squad squad) {
        long dono = usuario.id();
        if (squad.id() != null && !jpa.existsByIdAndUsuarioId(squad.id(), dono))
            throw new RecursoNaoEncontradoException("Squad " + squad.id() + " nao encontrado");
        return jpa.save(SquadEntity.de(squad, dono)).paraDominio();
    }

    @Override
    public Optional<Squad> buscarPorId(long id) {
        return jpa.findByIdAndUsuarioId(id, usuario.id()).map(SquadEntity::paraDominio);
    }

    @Override
    public Optional<Squad> buscarPorSlug(String slug) {
        return jpa.findByUsuarioIdAndSlug(usuario.id(), slug).map(SquadEntity::paraDominio);
    }

    @Override
    public List<Squad> listar(boolean incluirArquivados) {
        return jpa.listar(usuario.id(), incluirArquivados).stream().map(SquadEntity::paraDominio).toList();
    }

    @Override
    public int proximaOrdem() {
        return jpa.proximaOrdem(usuario.id());
    }

    @Override
    public boolean remover(long id) {
        return jpa.apagar(id, usuario.id()) > 0;
    }
}
