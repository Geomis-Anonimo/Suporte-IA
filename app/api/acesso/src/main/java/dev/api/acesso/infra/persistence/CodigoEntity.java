package dev.api.acesso.infra.persistence;

import dev.api.acesso.core.domain.Finalidade;
import dev.api.acesso.core.domain.Registros.CodigoVerificacao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Espelho da tabela {@code codigo_verificacao} (so hashes). */
@Entity
@Table(name = "codigo_verificacao")
class CodigoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "usuario_id")
    private long usuarioId;
    @Enumerated(EnumType.STRING)
    private Finalidade finalidade;
    @Column(name = "desafio_hash")
    private String desafioHash;
    @Column(name = "codigo_hash")
    private String codigoHash;
    @Column(name = "expira_em")
    private Instant expiraEm;
    private int tentativas;
    @Column(name = "usado_em")
    private Instant usadoEm;
    @Column(name = "criado_em")
    private Instant criadoEm;

    protected CodigoEntity() { }

    static CodigoEntity de(CodigoVerificacao c) {
        CodigoEntity e = new CodigoEntity();
        e.id = c.id();
        e.usuarioId = c.usuarioId();
        e.finalidade = c.finalidade();
        e.desafioHash = c.desafioHash();
        e.codigoHash = c.codigoHash();
        e.expiraEm = c.expiraEm();
        e.tentativas = c.tentativas();
        e.usadoEm = c.usadoEm();
        e.criadoEm = c.criadoEm();
        return e;
    }

    CodigoVerificacao paraDominio() {
        return new CodigoVerificacao(id, usuarioId, finalidade, desafioHash, codigoHash, expiraEm, tentativas, usadoEm, criadoEm);
    }
}
