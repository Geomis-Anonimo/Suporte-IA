package dev.api.agente.infra.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Espelho da tabela {@code discord_vinculo}: uma linha por usuario (codigo pendente e/ou vinculo). */
@Entity
@Table(name = "discord_vinculo")
class DiscordVinculoEntity {
    @Id
    @Column(name = "usuario_id")
    private Long usuarioId;
    @Column(name = "discord_id")
    private String discordId;
    @Column(name = "codigo_hash")
    private String codigoHash;
    @Column(name = "codigo_expira_em")
    private Instant codigoExpiraEm;
    @Column(name = "vinculado_em")
    private Instant vinculadoEm;

    protected DiscordVinculoEntity() { }

    DiscordVinculoEntity(long usuarioId) {
        this.usuarioId = usuarioId;
    }

    long usuarioId() { return usuarioId; }

    String discordId() { return discordId; }

    boolean codigoValido(Instant agora) { return codigoHash != null && codigoExpiraEm != null && agora.isBefore(codigoExpiraEm); }

    void guardarCodigo(String hash, Instant expiraEm) {
        codigoHash = hash;
        codigoExpiraEm = expiraEm;
    }

    void vincular(String discordId, Instant agora) {
        this.discordId = discordId;
        vinculadoEm = agora;
        codigoHash = null;
        codigoExpiraEm = null;
    }
}
