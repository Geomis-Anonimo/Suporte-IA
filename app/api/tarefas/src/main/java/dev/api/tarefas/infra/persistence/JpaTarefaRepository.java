package dev.api.tarefas.infra.persistence;

import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.UsuarioAtualPort;
import dev.api.tarefas.core.application.port.TarefaRepository;
import dev.api.tarefas.core.domain.StatusTarefa;
import dev.api.tarefas.core.domain.Tarefa;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.jpa.domain.Specification;

/** Adaptador JPA (PostgreSQL) da porta {@link TarefaRepository}, sempre restrito ao usuario da sessao. */
public class JpaTarefaRepository implements TarefaRepository {

    /** Ordem do board: coluna (ordem do enum), depois posicao na coluna, depois id. */
    private static final Comparator<Tarefa> ORDEM_DO_BOARD = Comparator
            .comparing(Tarefa::status)
            .thenComparingDouble(Tarefa::ordem)
            .thenComparing(Tarefa::id);

    private final TarefaJpaRepository jpa;
    private final UsuarioAtualPort usuario;

    public JpaTarefaRepository(TarefaJpaRepository jpa, UsuarioAtualPort usuario) {
        this.jpa = jpa;
        this.usuario = usuario;
    }

    @Override
    public Tarefa salvar(Tarefa tarefa) {
        long dono = usuario.id();
        if (tarefa.id() != null && !jpa.existsByIdAndUsuarioId(tarefa.id(), dono))
            throw new RecursoNaoEncontradoException("Tarefa " + tarefa.id() + " nao encontrada");
        return jpa.save(TarefaEntity.de(tarefa, dono)).paraDominio();
    }

    @Override
    public Optional<Tarefa> buscarPorId(long id) {
        return jpa.findByIdAndUsuarioId(id, usuario.id()).map(TarefaEntity::paraDominio);
    }

    @Override
    public List<Tarefa> listar(Filtro filtro) {
        return jpa.findAll(comFiltro(usuario.id(), filtro)).stream()
                .map(TarefaEntity::paraDominio)
                .sorted(ORDEM_DO_BOARD)
                .toList();
    }

    @Override
    public List<Tarefa> listarColuna(long squadId, StatusTarefa status) {
        return jpa.findByUsuarioIdAndSquadIdAndStatusOrderByOrdemAscIdAsc(usuario.id(), squadId, status).stream()
                .map(TarefaEntity::paraDominio).toList();
    }

    @Override
    public double maiorOrdem(long squadId, StatusTarefa status) {
        return jpa.maiorOrdem(usuario.id(), squadId, status);
    }

    @Override
    public void atualizarOrdens(Map<Long, Double> ordemPorId) {
        List<TarefaEntity> tarefas = jpa.findByIdInAndUsuarioId(ordemPorId.keySet(), usuario.id());
        tarefas.forEach(t -> t.mudarOrdem(ordemPorId.get(t.id())));
        jpa.saveAll(tarefas);
    }

    @Override
    public int contarPorSquad(long squadId) {
        return Math.toIntExact(jpa.countByUsuarioIdAndSquadId(usuario.id(), squadId));
    }

    @Override
    public int contarPorProjeto(long projetoId) {
        return Math.toIntExact(jpa.countByUsuarioIdAndProjetoId(usuario.id(), projetoId));
    }

    @Override
    public Map<Long, Map<StatusTarefa, Long>> contagemPorSquad() {
        return agrupar(jpa.contarPorSquad(usuario.id()));
    }

    @Override
    public Map<Long, Map<StatusTarefa, Long>> contagemPorProjeto() {
        return agrupar(jpa.contarPorProjeto(usuario.id()));
    }

    @Override
    public boolean remover(long id) {
        return jpa.apagar(id, usuario.id()) > 0;
    }

    /** Filtros que o banco resolve (todos por parametro, nada concatenado no SQL), sempre com o dono. */
    private static Specification<TarefaEntity> comFiltro(long dono, Filtro f) {
        return (raiz, consulta, cb) -> {
            List<Predicate> condicoes = new ArrayList<>();
            condicoes.add(cb.equal(raiz.get("usuarioId"), dono));
            if (f.squadId() != null) condicoes.add(cb.equal(raiz.get("squadId"), f.squadId()));
            if (f.projetoId() != null) {
                condicoes.add(f.projetoId() == 0
                        ? cb.isNull(raiz.get("projetoId"))
                        : cb.equal(raiz.get("projetoId"), f.projetoId()));
            }
            if (!f.status().isEmpty()) condicoes.add(raiz.get("status").in(f.status()));
            if (f.prioridade() != null) condicoes.add(cb.equal(raiz.get("prioridade"), f.prioridade()));
            if (f.concluidasDesde() != null) {
                condicoes.add(cb.or(
                        cb.notEqual(raiz.get("status"), StatusTarefa.FEITO),
                        cb.greaterThanOrEqualTo(raiz.get("concluidaEm"), f.concluidasDesde())));
            }
            return cb.and(condicoes.toArray(Predicate[]::new));
        };
    }

    private static Map<Long, Map<StatusTarefa, Long>> agrupar(List<TarefaJpaRepository.Contagem> linhas) {
        Map<Long, Map<StatusTarefa, Long>> r = new HashMap<>();
        for (TarefaJpaRepository.Contagem c : linhas) {
            r.computeIfAbsent(c.getChave(), k -> new EnumMap<>(StatusTarefa.class)).put(c.getStatus(), c.getTotal());
        }
        return r;
    }
}
