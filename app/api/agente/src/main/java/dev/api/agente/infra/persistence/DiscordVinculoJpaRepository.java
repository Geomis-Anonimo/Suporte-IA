package dev.api.agente.infra.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Consultas do vinculo com o Discord: por usuario (sessao) ou por ID do Discord / codigo (bot). */
public interface DiscordVinculoJpaRepository extends JpaRepository<DiscordVinculoEntity, Long> {

    Optional<DiscordVinculoEntity> findByDiscordId(String discordId);

    Optional<DiscordVinculoEntity> findByCodigoHash(String codigoHash);
}
