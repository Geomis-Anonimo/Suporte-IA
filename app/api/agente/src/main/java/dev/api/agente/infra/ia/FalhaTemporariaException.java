package dev.api.agente.infra.ia;

import dev.api.agente.core.application.ErroDoProvedorException;

/** Falha do provedor que vale uma nova tentativa (5xx ou tempo esgotado). */
class FalhaTemporariaException extends ErroDoProvedorException {
    FalhaTemporariaException(String mensagem) { super(mensagem, true); }
}
