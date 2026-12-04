package dev.api.tarefas.infra.persistence;

import dev.api.tarefas.core.application.port.SquadRepository;
import dev.api.tarefas.core.domain.Squad;
import java.util.List;
import java.util.Optional;

/** Adaptador JPA (PostgreSQL) da porta {@link SquadRepository}. */
public class JpaSquadRepository implements SquadRepository {
    private final SquadJpaRepository jpa;

    public JpaSquadRepository(SquadJpaRepository jpa) { this.jpa = jpa; }

    @Override
    public Squad salvar(Squad squad) {
        return jpa.save(SquadEntity.de(squad)).paraDominio();
    }

    @Override
    public Optional<Squad> buscarPorId(long id) {
        return jpa.findById(id).map(SquadEntity::paraDominio);
    }

    @Override
    public Optional<Squad> buscarPorSlug(String slug) {
        return jpa.findBySlug(slug).map(SquadEntity::paraDominio);
    }

    @Override
    public List<Squad> listar(boolean incluirArquivados) {
        return jpa.listar(incluirArquivados).stream().map(SquadEntity::paraDominio).toList();
    }

    @Override
    public int proximaOrdem() {
        return jpa.proximaOrdem();
    }

    @Override
    public boolean remover(long id) {
        return jpa.apagar(id) > 0;
    }
}
