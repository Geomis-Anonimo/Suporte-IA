package dev.api.agente.core.application;

/**
 * Ultima barreira: o corpo que ia sair para o provedor ainda continha o valor de uma credencial cadastrada.
 * O envio e bloqueado (falha fechada). Vira HTTP 500 com mensagem fixa; o valor nunca aparece.
 */
public class SegredoNoEnvioException extends RuntimeException {
    public SegredoNoEnvioException() { super("Envio bloqueado: o conteudo ainda tinha um segredo cadastrado"); }
}
