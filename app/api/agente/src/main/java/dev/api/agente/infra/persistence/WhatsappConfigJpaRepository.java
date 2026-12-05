package dev.api.agente.infra.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/** Configuracao do WhatsApp por usuario (o id e o proprio usuario_id). */
public interface WhatsappConfigJpaRepository extends JpaRepository<WhatsappConfigEntity, Long> {
}
