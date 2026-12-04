package dev.api.acesso.core.application;

/** Pediu codigo demais (1 por minuto, 5 por hora). Vira HTTP 429. */
public class LimiteDeCodigoException extends RuntimeException {
    public LimiteDeCodigoException() { super("Aguarde um pouco antes de pedir outro codigo."); }
}
