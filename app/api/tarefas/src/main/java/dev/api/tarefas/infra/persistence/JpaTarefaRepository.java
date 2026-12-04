package dev.api.tarefas.infra.persistence;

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

/** Adaptador JPA (PostgreSQL) da porta {@link TarefaRepository}. */
public class JpaTarefaRepository implements TarefaRepository {

    /** Ordem do board: coluna (ordem do enum), depois posicao na coluna, depois id. */
    private static final Comparator<Tarefa> ORDEM_DO_BOARD = Comparator
            .comparing(Tarefa::status)
            .thenComparingDouble(Tarefa::ordem)
            .thenComparing(Tarefa::id);

    private final TarefaJpaRepository jpa;

    public JpaTarefaRepository(TarefaJpaRepository jpa) { this.jpa = jpa; }

    @Override
    public Tarefa salvar(Tarefa tarefa) {
        return jpa.save(TarefaEntity.de(tarefa)).paraDominio();
    }

    @Override
    public Optional<Tarefa> buscarPorId(long id) {
        return jpa.findById(id).map(TarefaEntity::paraDominio);
    }

    @Override
    public List<Tarefa> listar(Filtro filtro) {
        return jpa.findAll(comFiltro(filtro)).stream()
                .map(TarefaEntity::paraDominio)
                .sorted(ORDEM_DO_BOARD)
                .toList();
    }

    @Override
    public List<Tarefa> listarColuna(long squadId, StatusTarefa status) {
        return jpa.findBySquadIdAndStatusOrderByOrdemAscIdAsc(squadId, status).stream()
                .map(TarefaEntity::paraDominio).toList();
    }

    @Override
    public double maiorOrdem(long squadId, StatusTarefa status) {
        return jpa.maiorOrdem(squadId, status);
    }

    @Override
    public void atualizarOrdens(Map<Long, Double> ordemPorId) {
        List<TarefaEntity> tarefas = jpa.findAllById(ordemPorId.keySet());
        tarefas.forEach(t -> t.mudarOrdem(ordemPorId.get(t.id())));
        jpa.saveAll(tarefas);
    }

    @Override
    public int contarPorSquad(long squadId) {
        return Math.toIntExact(jpa.countBySquadId(squadId));
    }

    @Override
    public int contarPorProjeto(long projetoId) {
        return Math.toIntExact(jpa.countByProjetoId(projetoId));
    }

    @Override
    public Map<Long, Map<StatusTarefa, Long>> contagemPorSquad() {
        return agrupar(jpa.contarPorSquad());
    }

    @Override
    public Map<Long, Map<StatusTarefa, Long>> contagemPorProjeto() {
        return agrupar(jpa.contarPorProjeto());
    }

    @Override
    public boolean remover(long id) {
        return jpa.apagar(id) > 0;
    }

    /** Filtros que o banco resolve (todos por parametro, nada concatenado no SQL). */
    private static Specification<TarefaEntity> comFiltro(Filtro f) {
        return (raiz, consulta, cb) -> {
            List<Predicate> condicoes = new ArrayList<>();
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
