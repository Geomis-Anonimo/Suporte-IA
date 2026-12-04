package dev.api.agente.presentation.dto;

import dev.api.agente.core.application.ProvedorService.ResultadoTeste;
import dev.api.agente.core.application.port.CatalogoDeModelos.ModeloDisponivel;
import dev.api.agente.core.domain.ProvedorIA;
import dev.api.agente.core.domain.TipoProvedor;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Corpos das rotas /api/agente. Nenhuma resposta traz a chave: so os 4 ultimos caracteres. */
public final class AgenteDtos {
    private AgenteDtos() { }

    /** {@code urlBase} so no PERSONALIZADO (o OpenRouter tem endereco fixo). */
    public record ProvedorRequest(TipoProvedor tipo, String nome, String urlBase, String modelo, Integer limiteChamadasDia) { }

    public record ChaveRequest(@NotBlank String chave) { }

    public record ProvedorResponse(long id, TipoProvedor tipo, String nome, String urlBase, String modelo, boolean temChave,
                                   String chave, Integer limiteChamadasDia, boolean ativo, ZonedDateTime ultimoTesteEm,
                                   Boolean ultimoTesteOk) {
        public static ProvedorResponse de(ProvedorIA p, Long ativoId, ZoneId fuso) {
            return new ProvedorResponse(p.id(), p.tipo(), p.nome(), p.urlBase(), p.modelo(), p.temChave(),
                    p.temChave() ? "••••" + p.chaveFinal() : null, p.limiteChamadasDia(), p.id().equals(ativoId),
                    zona(p.ultimoTesteEm(), fuso), p.ultimoTesteOk());
        }
    }

    public record TesteResponse(boolean ok, String detalhe, BigDecimal usoUsd, BigDecimal limiteUsd) {
        public static TesteResponse de(ResultadoTeste r) {
            return new TesteResponse(r.ok(), r.detalhe(), r.uso(), r.limite());
        }
    }

    public record ModeloResponse(String id, String nome, BigDecimal entradaPorMilhaoUsd, BigDecimal saidaPorMilhaoUsd) {
        public static ModeloResponse de(ModeloDisponivel m) {
            return new ModeloResponse(m.id(), m.nome(), m.entradaPorMilhao(), m.saidaPorMilhao());
        }
    }

    private static ZonedDateTime zona(Instant i, ZoneId fuso) {
        return i == null ? null : i.atZone(fuso);
    }
}
