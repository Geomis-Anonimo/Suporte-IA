package dev.api.agente.presentation.controller;

import dev.api.agente.core.application.port.WhatsappGateway.WhatsappIndisponivelException;
import dev.api.agente.core.application.ErroDoProvedorException;
import dev.api.agente.core.application.LimiteDeUsoException;
import dev.api.agente.core.application.SegredoNoEnvioException;
import dev.api.agente.core.application.port.CifraPort.CifraIndisponivelException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Erros do modulo agente no formato {"erro": "..."}, com mensagens fixas (nada do provedor nem segredo volta). */
@RestControllerAdvice
public class AgenteExceptionHandler {

    @ExceptionHandler(CifraIndisponivelException.class)
    ResponseEntity<Map<String, String>> semChaveMestra(CifraIndisponivelException e) {
        return erro(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }

    @ExceptionHandler(ErroDoProvedorException.class)
    ResponseEntity<Map<String, String>> provedor(ErroDoProvedorException e) {
        return erro(HttpStatus.BAD_GATEWAY, e.getMessage());
    }

    @ExceptionHandler(WhatsappIndisponivelException.class)
    ResponseEntity<Map<String, String>> whatsapp(WhatsappIndisponivelException e) {
        return erro(HttpStatus.BAD_GATEWAY, e.getMessage());
    }

    @ExceptionHandler(LimiteDeUsoException.class)
    ResponseEntity<Map<String, String>> limite(LimiteDeUsoException e) {
        return erro(HttpStatus.TOO_MANY_REQUESTS, e.getMessage());
    }

    @ExceptionHandler(SegredoNoEnvioException.class)
    ResponseEntity<Map<String, String>> segredo(SegredoNoEnvioException e) {
        return erro(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage());
    }

    private static ResponseEntity<Map<String, String>> erro(HttpStatus status, String mensagem) {
        return ResponseEntity.status(status).body(Map.of("erro", mensagem));
    }
}
