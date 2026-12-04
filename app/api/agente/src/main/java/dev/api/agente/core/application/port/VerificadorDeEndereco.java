package dev.api.agente.core.application.port;

/** Confere se o host do provedor aponta so para a internet (nunca para a rede interna ou o cluster). */
public interface VerificadorDeEndereco {

    /** Lanca IllegalArgumentException se algum IP do host for interno (loopback, privado, link-local...). */
    void verificar(String urlBase);
}
