package dev.api.agente.core.application;

/**
 * O provedor de IA recusou ou falhou. A mensagem e fixa por situacao (chave invalida, sem credito, limite,
 * indisponivel): nada do corpo da resposta do provedor volta para quem chamou. Vira HTTP 502.
 */
public class ErroDoProvedorException extends RuntimeException {
    private final boolean temporario;

    public ErroDoProvedorException(String mensagem, boolean temporario) {
        super(mensagem);
        this.temporario = temporario;
    }

    /** Falha que vale tentar de novo (5xx, tempo esgotado). */
    public boolean temporario() {
        return temporario;
    }
}
