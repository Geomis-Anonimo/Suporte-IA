package dev.api.acesso.infra.persistence;

import dev.api.acesso.core.domain.Evento;
import dev.api.acesso.core.domain.Registros.RegistroAcesso;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Espelho da tabela {@code acesso_log}. */
@Entity
@Table(name = "acesso_log")
class AcessoLogEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "usuario_id")
    private Long usuarioId;
    @Enumerated(EnumType.STRING)
    private Evento evento;
    private String ip;
    private String detalhe;
    private Instant quando;

    protected AcessoLogEntity() { }

    static AcessoLogEntity de(RegistroAcesso r) {
        AcessoLogEntity e = new AcessoLogEntity();
        e.usuarioId = r.usuarioId();
        e.evento = r.evento();
        e.ip = r.ip();
        e.detalhe = r.detalhe();
        e.quando = r.quando();
        return e;
    }

    RegistroAcesso paraDominio() {
        return new RegistroAcesso(id, usuarioId, evento, ip, detalhe, quando);
    }
}
