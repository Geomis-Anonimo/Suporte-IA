package dev.api.agente.infra.persistence;

import dev.api.agente.core.application.port.VinculoDiscordRepository;
import dev.api.shared.core.port.UsuarioAtualPort;
import java.time.Instant;
import java.util.Optional;
import org.springframework.transaction.annotation.Transactional;

/** Adaptador JPA de {@link VinculoDiscordRepository}. Os metodos do usuario usam sempre o usuario da sessao. */
public class JpaVinculoDiscordRepository implements VinculoDiscordRepository {
    private final DiscordVinculoJpaRepository jpa;
    private final UsuarioAtualPort usuario;

    public JpaVinculoDiscordRepository(DiscordVinculoJpaRepository jpa, UsuarioAtualPort usuario) {
        this.jpa = jpa;
        this.usuario = usuario;
    }

    @Override
    public Optional<String> discordDoUsuarioAtual() {
        return discordDo(usuario.id());
    }

    @Override
    @Transactional
    public void guardarCodigo(String codigoHash, Instant expiraEm) {
        long dono = usuario.id();
        DiscordVinculoEntity e = jpa.findById(dono).orElseGet(() -> new DiscordVinculoEntity(dono));
        e.guardarCodigo(codigoHash, expiraEm);
        jpa.save(e);
    }

    @Override
    @Transactional
    public boolean desvincular() {
        long dono = usuario.id();
        if (!jpa.existsById(dono)) return false;
        jpa.deleteById(dono);
        return true;
    }

    @Override
    public Optional<Long> usuarioDoDiscord(String discordId) {
        return jpa.findByDiscordId(discordId).map(DiscordVinculoEntity::usuarioId);
    }

    @Override
    public Optional<String> discordDo(long usuarioId) {
        return jpa.findById(usuarioId).map(DiscordVinculoEntity::discordId);
    }

    @Override
    @Transactional
    public Optional<Long> vincular(String codigoHash, String discordId, Instant agora) {
        Optional<DiscordVinculoEntity> dono = jpa.findByCodigoHash(codigoHash).filter(e -> e.codigoValido(agora));
        if (dono.isEmpty()) return Optional.empty();
        Optional<DiscordVinculoEntity> jaVinculado = jpa.findByDiscordId(discordId);
        if (jaVinculado.isPresent() && jaVinculado.get().usuarioId() != dono.get().usuarioId()) return Optional.empty();
        dono.get().vincular(discordId, agora);
        jpa.save(dono.get());
        return Optional.of(dono.get().usuarioId());
    }
}
