package dev.api.acesso.presentation.controller;

import dev.api.acesso.core.application.AcessoNegadoException;
import dev.api.acesso.core.application.LimiteDeCodigoException;
import dev.api.acesso.core.application.port.EmailPort.EmailIndisponivelException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Erros do modulo acesso no formato {"erro": "..."}. As mensagens sao fixas (nada da requisicao volta). */
@RestControllerAdvice
public class AcessoExceptionHandler {

    @ExceptionHandler(AcessoNegadoException.class)
    ResponseEntity<Map<String, String>> negado(AcessoNegadoException e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("erro", AcessoNegadoException.MENSAGEM));
    }

    @ExceptionHandler(LimiteDeCodigoException.class)
    ResponseEntity<Map<String, String>> limite(LimiteDeCodigoException e) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("erro", e.getMessage()));
    }

    @ExceptionHandler(EmailIndisponivelException.class)
    ResponseEntity<Map<String, String>> email(EmailIndisponivelException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("erro", "Envio de e-mail indisponivel no momento"));
    }
}
