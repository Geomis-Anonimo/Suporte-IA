package dev.api.acesso.core.application;

/**
 * Login recusado. A mensagem e sempre a mesma, seja senha errada, codigo errado, conta inexistente, espera
 * da escada ou IP bloqueado: quem tenta nao descobre o motivo. Vira HTTP 401.
 */
public class AcessoNegadoException extends RuntimeException {
    public static final String MENSAGEM = "Nao foi possivel entrar. Verifique os dados e tente novamente mais tarde.";

    public AcessoNegadoException() { super(MENSAGEM); }
}
