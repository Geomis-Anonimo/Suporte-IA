package dev.api.acesso.core.application;

import dev.api.acesso.core.application.port.AcessoLogRepository;
import dev.api.acesso.core.domain.Evento;
import dev.api.acesso.core.domain.Registros.RegistroAcesso;
import dev.api.shared.core.port.RelogioPort;

/** Grava eventos de acesso. Nunca recebe senha, codigo ou token: so ids, IP e um detalhe curto. */
public class Auditoria {
    private final AcessoLogRepository log;
    private final RelogioPort relogio;

    public Auditoria(AcessoLogRepository log, RelogioPort relogio) {
        this.log = log;
        this.relogio = relogio;
    }

    public void registrar(Long usuarioId, Evento evento, String ip, String detalhe) {
        log.registrar(new RegistroAcesso(null, usuarioId, evento, ip, detalhe, relogio.agora()));
    }
}
