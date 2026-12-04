package dev.api.agente.infra.ia;

import dev.api.agente.core.application.ErroDoProvedorException;
import java.net.URI;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.ResponseErrorHandler;

/** Traduz o status do provedor em mensagens fixas; o corpo da resposta de erro nunca e repassado. */
class ErrosDoProvedor implements ResponseErrorHandler {

    @Override
    public boolean hasError(ClientHttpResponse response) throws java.io.IOException {
        return response.getStatusCode().isError();
    }

    @Override
    public void handleError(URI url, HttpMethod method, ClientHttpResponse response) throws java.io.IOException {
        throw traduzir(response.getStatusCode());
    }

    static ErroDoProvedorException traduzir(HttpStatusCode status) {
        return switch (status.value()) {
            case 401, 403 -> new ErroDoProvedorException("Chave invalida ou sem permissao no provedor", false);
            case 402 -> new ErroDoProvedorException("Sem credito no provedor", false);
            case 404 -> new ErroDoProvedorException("Endereco ou modelo nao encontrado no provedor", false);
            case 429 -> new ErroDoProvedorException("Limite do provedor atingido; tente mais tarde", false);
            default -> status.is5xxServerError()
                    ? new FalhaTemporariaException("Provedor de IA indisponivel no momento")
                    : new ErroDoProvedorException("O provedor recusou o pedido (HTTP " + status.value() + ")", false);
        };
    }
}
