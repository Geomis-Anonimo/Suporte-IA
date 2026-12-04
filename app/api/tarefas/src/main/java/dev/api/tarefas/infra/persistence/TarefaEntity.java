package dev.api.tarefas.infra.persistence;

import dev.api.tarefas.core.domain.Prioridade;
import dev.api.tarefas.core.domain.StatusTarefa;
import dev.api.tarefas.core.domain.Tarefa;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Espelho da tabela {@code tarefa}. O core usa o record {@link Tarefa}; a conversao fica aqui. */
@Entity
@Table(name = "tarefa")
class TarefaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Dono (vem sempre do usuario da sessao, nunca da requisicao). */
    @Column(name = "usuario_id")
    private long usuarioId;
    @Column(name = "squad_id")
    private long squadId;
    @Column(name = "projeto_id")
    private Long projetoId;
    private String titulo;
    private String descricao;
    @Enumerated(EnumType.STRING)
    private StatusTarefa status;
    @Column(name = "motivo_bloqueio")
    private String motivoBloqueio;
    @Enumerated(EnumType.STRING)
    private Prioridade prioridade;
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> tags;
    private String link;
    private double ordem;
    @Column(name = "criada_em")
    private Instant criadaEm;
    @Column(name = "atualizada_em")
    private Instant atualizadaEm;
    @Column(name = "concluida_em")
    private Instant concluidaEm;

    protected TarefaEntity() { }

    static TarefaEntity de(Tarefa t, long usuarioId) {
        TarefaEntity e = new TarefaEntity();
        e.id = t.id();
        e.usuarioId = usuarioId;
        e.squadId = t.squadId();
        e.projetoId = t.projetoId();
        e.titulo = t.titulo();
        e.descricao = t.descricao();
        e.status = t.status();
        e.motivoBloqueio = t.motivoBloqueio();
        e.prioridade = t.prioridade();
        e.tags = t.tags();
        e.link = t.link();
        e.ordem = t.ordem();
        e.criadaEm = t.criadaEm();
        e.atualizadaEm = t.atualizadaEm();
        e.concluidaEm = t.concluidaEm();
        return e;
    }

    Tarefa paraDominio() {
        return new Tarefa(id, squadId, projetoId, titulo, descricao, status, motivoBloqueio, prioridade, tags, link,
                ordem, criadaEm, atualizadaEm, concluidaEm);
    }

    Long id() { return id; }

    void mudarOrdem(double novaOrdem) { ordem = novaOrdem; }
}
