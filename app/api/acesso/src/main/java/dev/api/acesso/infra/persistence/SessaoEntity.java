package dev.api.acesso.infra.persistence;

import dev.api.acesso.core.domain.Registros.AparelhoConfiavel;
import dev.api.acesso.core.domain.Registros.Sessao;
import dev.api.acesso.core.domain.Registros.TokenPessoal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;

/** Espelho da tabela {@code sessao} (so o hash do token). */
@Entity
@Table(name = "sessao")
class SessaoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "usuario_id")
    private long usuarioId;
    @Column(name = "token_hash")
    private String tokenHash;
    @Column(name = "criada_em")
    private Instant criadaEm;
    @Column(name = "ultimo_uso_em")
    private Instant ultimoUsoEm;
    @Column(name = "expira_em")
    private Instant expiraEm;
    @Column(name = "expira_de_vez_em")
    private Instant expiraDeVezEm;
    @Column(name = "inatividade_seg")
    private int inatividadeSeg;
    private String ip;
    @Column(name = "user_agent")
    private String userAgent;

    protected SessaoEntity() { }

    static SessaoEntity de(Sessao s) {
        SessaoEntity e = new SessaoEntity();
        e.id = s.id();
        e.usuarioId = s.usuarioId();
        e.tokenHash = s.tokenHash();
        e.criadaEm = s.criadaEm();
        e.ultimoUsoEm = s.ultimoUsoEm();
        e.expiraEm = s.expiraEm();
        e.expiraDeVezEm = s.expiraDeVezEm();
        e.inatividadeSeg = Math.toIntExact(s.inatividade().toSeconds());
        e.ip = s.ip();
        e.userAgent = s.userAgent();
        return e;
    }

    Sessao paraDominio() {
        return new Sessao(id, usuarioId, tokenHash, criadaEm, ultimoUsoEm, expiraEm, expiraDeVezEm,
                Duration.ofSeconds(inatividadeSeg), ip, userAgent);
    }
}
