package dev.api.acesso.infra.persistence;

import dev.api.acesso.core.domain.Registros.IpBloqueado;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Espelho da tabela {@code ip_bloqueado}. */
@Entity
@Table(name = "ip_bloqueado")
class IpBloqueadoEntity {
    @Id
    private String ip;
    private String motivo;
    @Column(name = "bloqueado_em")
    private Instant bloqueadoEm;
    @Column(name = "bloqueado_por")
    private Long bloqueadoPor;

    protected IpBloqueadoEntity() { }

    static IpBloqueadoEntity de(IpBloqueado b) {
        IpBloqueadoEntity e = new IpBloqueadoEntity();
        e.ip = b.ip();
        e.motivo = b.motivo();
        e.bloqueadoEm = b.bloqueadoEm();
        e.bloqueadoPor = b.bloqueadoPor();
        return e;
    }

    IpBloqueado paraDominio() {
        return new IpBloqueado(ip, motivo, bloqueadoEm, bloqueadoPor);
    }
}
