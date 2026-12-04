package dev.api.agente.infra.jobs;

import dev.api.agente.infra.persistence.ConversaJpaRepository;
import dev.api.agente.infra.persistence.ProvedorJpaRepository;
import dev.api.shared.core.port.RelogioPort;
import java.time.Duration;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Retencao do agente (processo do sistema, todos os usuarios), diaria as 03:45: conversas sem uso ha 90 dias
 * (as mensagens vao junto, pela FK) e a auditoria do proxy de saida com mais de 90 dias.
 */
public class LimpezaAgenteJob {
    static final Duration RETENCAO = Duration.ofDays(90);

    private final ConversaJpaRepository conversas;
    private final ProvedorJpaRepository provedores;
    private final RelogioPort relogio;

    public LimpezaAgenteJob(ConversaJpaRepository conversas, ProvedorJpaRepository provedores, RelogioPort relogio) {
        this.conversas = conversas;
        this.provedores = provedores;
        this.relogio = relogio;
    }

    @Scheduled(cron = "${agente.limpeza.cron:0 45 3 * * *}", zone = "${api.fuso}")
    public void executar() {
        var limite = relogio.agora().minus(RETENCAO);
        conversas.apagarParadasAntesDe(limite);
        provedores.apagarMascaramentoAntesDe(limite);
    }
}
