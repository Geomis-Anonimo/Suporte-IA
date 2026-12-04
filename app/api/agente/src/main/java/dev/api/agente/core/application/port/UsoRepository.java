package dev.api.agente.core.application.port;

import java.time.LocalDate;

/** Contador de chamadas ao modelo por provedor e dia (do usuario da sessao). */
public interface UsoRepository {

    int chamadas(long provedorId, LocalDate dia);

    void registrarChamada(long provedorId, LocalDate dia);

    /** Auditoria do proxy de saida: quantos segredos de cada tipo foram mascarados (nunca os valores). */
    void registrarMascaramento(String tipo, int quantidade);
}
