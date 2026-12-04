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

/** Espelho da tabela {@code token_pessoal} (so o hash do token). */
@Entity
@Table(name = "token_pessoal")
class TokenPessoalEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "usuario_id")
    private long usuarioId;
    private String nome;
    private String prefixo;
    @Column(name = "token_hash")
    private String tokenHash;
    @Column(name = "criado_em")
    private Instant criadoEm;
    @Column(name = "expira_em")
    private Instant expiraEm;
    @Column(name = "ultimo_uso_em")
    private Instant ultimoUsoEm;
    @Column(name = "revogado_em")
    private Instant revogadoEm;

    protected TokenPessoalEntity() { }

    static TokenPessoalEntity de(TokenPessoal t) {
        TokenPessoalEntity e = new TokenPessoalEntity();
        e.id = t.id();
        e.usuarioId = t.usuarioId();
        e.nome = t.nome();
        e.prefixo = t.prefixo();
        e.tokenHash = t.tokenHash();
        e.criadoEm = t.criadoEm();
        e.expiraEm = t.expiraEm();
        e.ultimoUsoEm = t.ultimoUsoEm();
        e.revogadoEm = t.revogadoEm();
        return e;
    }

    TokenPessoal paraDominio() {
        return new TokenPessoal(id, usuarioId, nome, prefixo, tokenHash, criadoEm, expiraEm, ultimoUsoEm, revogadoEm);
    }
}
