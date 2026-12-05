package dev.api.agente.infra.persistence;

import dev.api.agente.core.domain.Monitorado;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Espelho da tabela {@code whatsapp_monitorado}. */
@Entity
@Table(name = "whatsapp_monitorado")
class MonitoradoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    /** Dono (vem sempre do usuario da sessao, nunca da requisicao). */
    @Column(name = "usuario_id")
    private long usuarioId;
    private String jid;
    private String nome;
    @Enumerated(EnumType.STRING)
    private Monitorado.Tipo tipo;
    @Enumerated(EnumType.STRING)
    private Monitorado.Modo modo;
    private boolean ativo;
    @Column(name = "criado_em")
    private Instant criadoEm;

    protected MonitoradoEntity() { }

    static MonitoradoEntity de(long usuarioId, Monitorado m) {
        MonitoradoEntity e = new MonitoradoEntity();
        e.id = m.id();
        e.usuarioId = usuarioId;
        e.jid = m.jid();
        e.nome = m.nome();
        e.tipo = m.tipo();
        e.modo = m.modo();
        e.ativo = m.ativo();
        e.criadoEm = m.criadoEm();
        return e;
    }

    Monitorado paraDominio() {
        return new Monitorado(id, jid, nome, tipo, modo, ativo, criadoEm);
    }
}
