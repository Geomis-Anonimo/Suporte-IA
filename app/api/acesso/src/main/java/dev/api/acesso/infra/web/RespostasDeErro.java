package dev.api.acesso.infra.web;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Erros escritos fora dos controllers (filtro e Spring Security), no mesmo formato {"erro": "..."}. */
final class RespostasDeErro {
    private RespostasDeErro() { }

    /** {@code mensagem} e sempre um texto fixo do codigo (nunca dado da requisicao), entao nao precisa escapar. */
    static void escrever(HttpServletResponse res, int status, String mensagem) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json");
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        res.getWriter().write("{\"erro\":\"" + mensagem + "\"}");
    }
}
