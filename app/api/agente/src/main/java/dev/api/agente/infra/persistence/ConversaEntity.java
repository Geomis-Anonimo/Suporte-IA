package dev.api.agente.infra.persistence;

import dev.api.agente.core.domain.Conversa;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Espelho da tabela {@code conversa}. */
@Entity
@Table(name = "conversa")
class ConversaEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    /** Dono (vem sempre do usuario da sessao, nunca da requisicao). */
    @Column(name = "usuario_id")
    private long usuarioId;
    private String canal;
    private String titulo;
    @Column(name = "criada_em")
    private Instant criadaEm;
    @Column(name = "atualizada_em")
    private Instant atualizadaEm;

    protected ConversaEntity() { }

    static ConversaEntity nova(long usuarioId, String canal, Instant quando) {
        ConversaEntity e = new ConversaEntity();
        e.usuarioId = usuarioId;
        e.canal = canal;
        e.criadaEm = quando;
        e.atualizadaEm = quando;
        return e;
    }

    Conversa paraDominio() {
        return new Conversa(id, canal, titulo, criadaEm, atualizadaEm);
    }
}
