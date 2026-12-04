package dev.api.acesso.infra.jobs;

import dev.api.acesso.core.application.LimpezaService;
import org.springframework.scheduling.annotation.Scheduled;

/** Limpeza diaria das tabelas de acesso (padrao: 03:30, no fuso da api). */
public class LimpezaAcessoJob {
    private final LimpezaService limpeza;

    public LimpezaAcessoJob(LimpezaService limpeza) { this.limpeza = limpeza; }

    @Scheduled(cron = "${acesso.limpeza.cron:0 30 3 * * *}", zone = "${api.fuso}")
    public void executar() { limpeza.executar(); }
}
