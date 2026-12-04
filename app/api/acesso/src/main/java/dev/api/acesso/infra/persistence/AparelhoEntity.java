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

/** Espelho da tabela {@code aparelho_confiavel} (so o hash do token). */
@Entity
@Table(name = "aparelho_confiavel")
class AparelhoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "usuario_id")
    private long usuarioId;
    @Column(name = "token_hash")
    private String tokenHash;
    private String nome;
    @Column(name = "criado_em")
    private Instant criadoEm;
    @Column(name = "expira_em")
    private Instant expiraEm;
    @Column(name = "ultimo_uso_em")
    private Instant ultimoUsoEm;

    protected AparelhoEntity() { }

    static AparelhoEntity de(AparelhoConfiavel a) {
        AparelhoEntity e = new AparelhoEntity();
        e.id = a.id();
        e.usuarioId = a.usuarioId();
        e.tokenHash = a.tokenHash();
        e.nome = a.nome();
        e.criadoEm = a.criadoEm();
        e.expiraEm = a.expiraEm();
        e.ultimoUsoEm = a.ultimoUsoEm();
        return e;
    }

    AparelhoConfiavel paraDominio() {
        return new AparelhoConfiavel(id, usuarioId, tokenHash, nome, criadoEm, expiraEm, ultimoUsoEm);
    }
}
