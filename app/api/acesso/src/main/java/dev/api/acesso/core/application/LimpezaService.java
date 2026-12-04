package dev.api.acesso.core.application;

import dev.api.acesso.core.application.port.AcessoLogRepository;
import dev.api.acesso.core.application.port.CodigoRepository;
import dev.api.acesso.core.application.port.EscadaRepository;
import dev.api.acesso.core.application.port.SessaoRepository;
import dev.api.shared.core.port.RelogioPort;
import java.time.Duration;
import java.time.Instant;

/**
 * Limpeza diaria das tabelas que crescem sem parar: sessoes e aparelhos vencidos, codigos com mais de 1 dia,
 * escadas paradas ha 7 dias (sem espera ativa) e auditoria com mais de 1 ano.
 */
public class LimpezaService {
    private final SessaoRepository sessoes;
    private final CodigoRepository codigos;
    private final EscadaRepository escadas;
    private final AcessoLogRepository log;
    private final RelogioPort relogio;

    public LimpezaService(SessaoRepository sessoes, CodigoRepository codigos, EscadaRepository escadas,
                          AcessoLogRepository log, RelogioPort relogio) {
        this.sessoes = sessoes;
        this.codigos = codigos;
        this.escadas = escadas;
        this.log = log;
        this.relogio = relogio;
    }

    public void executar() {
        Instant agora = relogio.agora();
        sessoes.apagarVencidos(agora);
        codigos.apagarExpiradosAntesDe(agora.minus(Duration.ofDays(1)));
        escadas.apagarParadasAntesDe(agora.minus(Duration.ofDays(7)));
        log.apagarAntesDe(agora.minus(Duration.ofDays(365)));
    }
}
