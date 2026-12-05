package dev.api.agente.core.application.port;

import java.util.List;
import java.util.Optional;

/** O servico de WhatsApp (Evolution, na rede interna). Uma instancia por usuario. */
public interface WhatsappGateway {

    enum Estado { CONECTADO, AGUARDANDO_QR, DESCONECTADO }

    record Grupo(String jid, String nome) { }

    Estado estado(String instancia);

    /** Cria a instancia (se preciso) com o webhook e devolve o QR em data URL; vazio se ja estiver conectada. */
    Optional<String> conectar(String instancia);

    /** Sai da conta e apaga a instancia. */
    void desconectar(String instancia);

    List<Grupo> grupos(String instancia);

    /** @return o id da mensagem enviada (para o Geomis nao responder a si mesmo) */
    String enviarTexto(String instancia, String jid, String texto);

    /** Falha de comunicacao ou recusa do servico; a mensagem e fixa (nada do servico volta). */
    class WhatsappIndisponivelException extends RuntimeException {
        public WhatsappIndisponivelException(String mensagem) { super(mensagem); }
    }
}
