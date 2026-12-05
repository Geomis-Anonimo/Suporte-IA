package dev.api.shared.core.port;

/** Avisa um usuario pelo canal dele (hoje, DM do bot do Discord). Sem canal configurado, falha com o motivo. */
public interface NotificadorPort {
    void enviar(long usuarioId, String mensagem) throws NotificacaoException;

    class NotificacaoException extends Exception {
        public NotificacaoException(String mensagem, Throwable causa) { super(mensagem, causa); }
        public NotificacaoException(String mensagem) { super(mensagem); }
    }
}
