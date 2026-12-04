package dev.api.tarefas.infra.persistence;

import dev.api.tarefas.core.application.port.ProjetoRepository;
import dev.api.tarefas.core.domain.Projeto;
import java.util.List;
import java.util.Optional;

/** Adaptador JPA (PostgreSQL) da porta {@link ProjetoRepository}. */
public class JpaProjetoRepository implements ProjetoRepository {
    private final ProjetoJpaRepository jpa;

    public JpaProjetoRepository(ProjetoJpaRepository jpa) { this.jpa = jpa; }

    @Override
    public Projeto salvar(Projeto projeto) {
        return jpa.save(ProjetoEntity.de(projeto)).paraDominio();
    }

    @Override
    public Optional<Projeto> buscarPorId(long id) {
        return jpa.findById(id).map(ProjetoEntity::paraDominio);
    }

    @Override
    public Optional<Projeto> buscarPorSlug(long squadId, String slug) {
        return jpa.findBySquadIdAndSlug(squadId, slug).map(ProjetoEntity::paraDominio);
    }

    @Override
    public List<Projeto> listar(Long squadId, boolean incluirArquivados) {
        return jpa.listar(squadId, incluirArquivados).stream().map(ProjetoEntity::paraDominio).toList();
    }

    @Override
    public int contarPorSquad(long squadId) {
        return Math.toIntExact(jpa.countBySquadId(squadId));
    }

    @Override
    public boolean remover(long id) {
        return jpa.apagar(id) > 0;
    }
}
