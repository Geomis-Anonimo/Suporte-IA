package dev.api.agente.core.application;

import dev.api.agente.core.application.port.WhatsappGateway.WhatsappIndisponivelException;
import dev.api.shared.core.port.NotificadorPort;

/**
 * O notificador do sistema (avisos de lembrete, alertas de login e do WhatsApp): tenta o grupo do Geomis no
 * WhatsApp e, se nao der (sem grupo, desconectado, falha), a DM do bot do Discord. Spec §7.2 e §9.5.
 */
public class NotificadorDosCanais implements NotificadorPort {
    private final CanalWhatsapp whatsapp;
    private final NotificadorPort discord;

    public NotificadorDosCanais(CanalWhatsapp whatsapp, NotificadorPort discord) {
        this.whatsapp = whatsapp;
        this.discord = discord;
    }

    @Override
    public void enviar(long usuarioId, String mensagem) throws NotificacaoException {
        String motivoWhatsapp;
        try {
            whatsapp.enviarAoGrupo(usuarioId, mensagem);
            return;
        } catch (WhatsappIndisponivelException e) {
            motivoWhatsapp = e.getMessage();
        }
        try {
            discord.enviar(usuarioId, mensagem);
        } catch (NotificacaoException e) {
            throw new NotificacaoException("WhatsApp: " + motivoWhatsapp + "; Discord: " + e.getMessage(), e);
        }
    }
}
