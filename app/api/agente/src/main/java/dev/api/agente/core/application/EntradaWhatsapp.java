package dev.api.agente.core.application;

import dev.api.agente.core.application.port.WhatsappGateway.WhatsappIndisponivelException;
import dev.api.agente.core.application.port.WhatsappRepository;
import dev.api.agente.core.domain.ConfigWhatsapp;
import dev.api.agente.core.domain.Monitorado;
import dev.api.shared.core.port.NotificadorPort;
import dev.api.shared.core.port.NotificadorPort.NotificacaoException;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Mensagens que chegam pelo webhook do WhatsApp. Regras (spec §7.2):
 * <ul>
 *   <li>no grupo do Geomis, so mensagem "enviada por mim" (fromMe) e que nao seja do proprio Geomis vira comando;
 *       a de qualquer outra pessoa e ignorada (ninguem de fora se passa pelo dono escrevendo "[geomis]");</li>
 *   <li>fora dele, nada vira comando: so os chats monitorados e ativos geram alerta; o resto e descartado aqui;</li>
 *   <li>o texto de terceiros nunca vai para o modelo nem e gravado: so um trecho curto no alerta.</li>
 * </ul>
 */
public class EntradaWhatsapp {
    private static final Logger LOG = Logger.getLogger(EntradaWhatsapp.class.getName());
    static final String CANAL = "WHATSAPP";
    static final int MAX_TRECHO = 300;
    static final int MAX_COMANDO = ConversaService.MAX_TEXTO;

    /** O que importa de uma mensagem recebida (o adaptador do webhook monta a partir do JSON). */
    public record Recebida(String instancia, String jid, boolean doDono, String id, String autor, String texto) { }

    private final WhatsappRepository repo;
    private final CanalWhatsapp canal;
    private final ConversaPorCanal conversa;
    private final NotificadorPort notificador;

    public EntradaWhatsapp(WhatsappRepository repo, CanalWhatsapp canal, ConversaPorCanal conversa, NotificadorPort notificador) {
        this.repo = repo;
        this.canal = canal;
        this.conversa = conversa;
        this.notificador = notificador;
    }

    public void receber(Recebida m) {
        Optional<Long> dono = CanalWhatsapp.usuarioDa(m.instancia());
        if (dono.isEmpty() || m.jid() == null || m.texto() == null || m.texto().isBlank()) return;
        long usuarioId = dono.get();
        ConfigWhatsapp config = repo.configDe(usuarioId);

        if (m.jid().equals(config.grupoGeomisJid())) {
            if (m.doDono() && !canal.doGeomis(m.id(), m.texto())) comando(usuarioId, m.texto());
            return;
        }
        if (m.doDono()) return; // o que eu mesmo escrevo em outros chats nao gera alerta
        repo.monitoradoAtivoDe(usuarioId, m.jid()).ifPresent(monitorado -> avaliar(usuarioId, config, monitorado, m));
    }

    private void comando(long usuarioId, String texto) {
        String pedido = texto.length() > MAX_COMANDO ? texto.substring(0, MAX_COMANDO) : texto;
        conversa.responder(usuarioId, CANAL, pedido, null).ifPresent(resposta -> {
            try {
                canal.enviarAoGrupo(usuarioId, resposta);
            } catch (WhatsappIndisponivelException e) {
                LOG.warning("Resposta do Geomis nao enviada ao WhatsApp: " + e.getMessage());
            }
        });
    }

    private void avaliar(long usuarioId, ConfigWhatsapp config, Monitorado monitorado, Recebida m) {
        Optional<String> regra = monitorado.modo() == Monitorado.Modo.TODAS ? Optional.of("todas") : config.palavraEm(m.texto());
        if (regra.isEmpty()) return;
        String autor = m.autor() == null || m.autor().isBlank() ? "alguém" : m.autor().strip();
        String trecho = m.texto().strip();
        if (trecho.length() > MAX_TRECHO) trecho = trecho.substring(0, MAX_TRECHO) + "…";
        String onde = monitorado.tipo() == Monitorado.Tipo.GRUPO ? " no grupo " + monitorado.nome() : "";
        String motivo = monitorado.modo() == Monitorado.Modo.TODAS ? "" : " (\"" + regra.get() + "\")";
        String alerta = "📱 Mensagem" + motivo + " de " + autor + onde + ":\n" + trecho;
        try {
            notificador.enviar(usuarioId, alerta);
        } catch (NotificacaoException | RuntimeException e) {
            LOG.log(Level.WARNING, "Alerta do WhatsApp nao enviado: " + e.getMessage());
        }
    }
}
