package dev.api.agente.core.application.port;

/**
 * Cifra simetrica autenticada (AES-256-GCM na infra) com a chave mestra fora do banco. O {@code contexto} entra como
 * dado autenticado: um valor cifrado para um usuario nao decifra se for copiado para outro.
 */
public interface CifraPort {

    boolean disponivel();

    byte[] cifrar(String texto, String contexto);

    String decifrar(byte[] cifrado, String contexto);

    /** Sem AGENTE_CHAVE_MESTRA: o agente fica desligado. Vira HTTP 503. */
    class CifraIndisponivelException extends RuntimeException {
        public CifraIndisponivelException() {
            super("Chave mestra ausente: defina AGENTE_CHAVE_MESTRA (32 bytes em base64; gere com: openssl rand -base64 32)");
        }
    }
}
