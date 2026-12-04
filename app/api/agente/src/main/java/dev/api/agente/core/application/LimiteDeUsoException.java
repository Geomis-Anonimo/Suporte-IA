package dev.api.agente.core.application;

/** Limite de chamadas (ou de gasto) do dia atingido. Vira HTTP 429. */
public class LimiteDeUsoException extends RuntimeException {
    public LimiteDeUsoException(String mensagem) { super(mensagem); }
}
