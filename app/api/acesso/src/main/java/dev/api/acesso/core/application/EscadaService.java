package dev.api.acesso.core.application;

import dev.api.acesso.core.application.port.EscadaRepository;
import dev.api.acesso.core.application.port.IpBloqueadoRepository;
import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.EscadaDeEspera;
import dev.api.acesso.core.domain.Evento;
import dev.api.acesso.core.domain.Usuario;
import dev.api.shared.core.port.NotificadorPort;
import dev.api.shared.core.port.NotificadorPort.NotificacaoException;
import dev.api.shared.core.port.RelogioPort;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Escada de espera por conta e por IP (ver {@link EscadaDeEspera}) e bloqueio de IP.
 * Durante a espera, ou com o IP bloqueado, a tentativa e recusada sem conferir a senha e sem subir a escada.
 * Contas nunca sao bloqueadas: so IPs (para um atacante nao conseguir trancar o dono para fora).
 */
public class EscadaService {
    private static final Logger LOG = Logger.getLogger(EscadaService.class.getName());

    private final EscadaRepository escadas;
    private final IpBloqueadoRepository ips;
    private final UsuarioRepository usuarios;
    private final NotificadorPort notificador;
    private final Auditoria auditoria;
    private final RelogioPort relogio;

    public EscadaService(EscadaRepository escadas, IpBloqueadoRepository ips, UsuarioRepository usuarios,
                         NotificadorPort notificador,
                         Auditoria auditoria, RelogioPort relogio) {
        this.escadas = escadas;
        this.ips = ips;
        this.usuarios = usuarios;
        this.notificador = notificador;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    /** Recusa (com a mensagem generica) se o IP esta bloqueado ou se a conta ou o IP estao em espera. */
    public void verificarLiberado(Long usuarioId, String ip) {
        if (ips.bloqueado(ip)) {
            auditoria.registrar(usuarioId, Evento.IP_BLOQUEADO, ip, null);
            throw new AcessoNegadoException();
        }
        Instant agora = relogio.agora();
        for (String chave : chaves(usuarioId, ip)) {
            if (escadas.buscar(chave).filter(e -> e.emEspera(agora)).isPresent()) {
                auditoria.registrar(usuarioId, Evento.EM_ESPERA, ip, null);
                throw new AcessoNegadoException();
            }
        }
    }

    /** Senha ou codigo errado: sobe a escada da conta (se conhecida) e do IP; no 15o erro, alerta os admins. */
    public void registrarErro(Usuario usuario, String ip, Evento evento) {
        Long usuarioId = usuario == null ? null : usuario.id();
        auditoria.registrar(usuarioId, evento, ip, null);
        Instant agora = relogio.agora();
        for (String chave : chaves(usuarioId, ip)) {
            EscadaDeEspera escada = escadas.buscar(chave).orElse(EscadaDeEspera.nova(chave)).comErro(agora);
            if (escada.precisaAlertar()) {
                alertar(usuario, ip, chave);
                escada = escada.comAlerta(agora);
            }
            escadas.salvar(escada, agora);
        }
    }

    /** Login completo (senha + codigo) zera a escada da conta e do IP. */
    public void zerar(Long usuarioId, String ip) {
        chaves(usuarioId, ip).forEach(escadas::apagar);
    }

    private void alertar(Usuario usuario, String ip, String chave) {
        String alvo = chave.startsWith("conta:") ? "na conta *" + usuario.nome() + "*" : "a partir de um mesmo IP";
        String texto = "⚠️ Geomis: " + EscadaDeEspera.ERROS_PARA_ALERTA + " tentativas erradas seguidas de login "
                + alvo + " (ultimo IP: " + ip + "). Pode ser um ataque. Se for, bloqueie o IP na tela Usuarios "
                + "(aba IPs bloqueados) ou pela rota POST /api/admin/ips-bloqueados.";
        auditoria.registrar(usuario == null ? null : usuario.id(), Evento.ALERTA_ATAQUE, ip, chave);
        for (Usuario admin : usuarios.listar()) {
            if (!admin.admin() || !admin.ativo() || admin.excluidoEm() != null) continue;
            try {
                notificador.enviar(admin.id(), texto);
            } catch (NotificacaoException | RuntimeException e) {
                LOG.log(Level.WARNING, "Falha ao enviar o alerta de tentativas de login: " + e.getMessage());
            }
        }
    }

    private static List<String> chaves(Long usuarioId, String ip) {
        List<String> chaves = new ArrayList<>(2);
        if (usuarioId != null) chaves.add(EscadaDeEspera.chaveConta(usuarioId));
        if (ip != null) chaves.add(EscadaDeEspera.chaveIp(ip));
        return chaves;
    }
}
