package dev.api.acesso.core.application.port;

/** Envio de e-mail (SMTP). O texto nunca leva link com token nem dados de conversa: so o codigo e a validade. */
public interface EmailPort {

    void enviar(String para, String assunto, String texto);

    /** Envio nao configurado ou falhou. Vira HTTP 503, sem detalhes do servidor de e-mail. */
    class EmailIndisponivelException extends RuntimeException {
        public EmailIndisponivelException(String mensagem, Throwable causa) { super(mensagem, causa); }
    }
}
