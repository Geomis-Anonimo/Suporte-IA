package dev.api.agente.infra.ia;

import dev.api.agente.core.application.SegredoNoEnvioException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

/**
 * Ultima barreira, no proprio cliente HTTP: procura nos bytes do corpo que vai sair o valor exato de cada credencial
 * cadastrada. Se achar, nao envia (falha fechada). Pega um eventual bug que pule o proxy de saida. A chave usada na
 * autenticacao vai no cabecalho Authorization, que nao e examinado.
 */
class GuardaFinal implements ClientHttpRequestInterceptor {
    private static final Logger LOG = LoggerFactory.getLogger(GuardaFinal.class);

    private final List<byte[]> segredos;

    GuardaFinal(List<String> valores) {
        this.segredos = valores.stream().filter(v -> v != null && v.length() >= 8)
                .map(v -> v.getBytes(StandardCharsets.UTF_8)).toList();
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] corpo, ClientHttpRequestExecution execucao)
            throws IOException {
        for (byte[] segredo : segredos) {
            if (contem(corpo, segredo)) {
                LOG.error("Envio ao provedor de IA bloqueado: o corpo continha uma credencial cadastrada");
                throw new SegredoNoEnvioException();
            }
        }
        return execucao.execute(request, corpo);
    }

    static boolean contem(byte[] texto, byte[] trecho) {
        outer:
        for (int i = 0; i <= texto.length - trecho.length; i++) {
            for (int j = 0; j < trecho.length; j++) if (texto[i + j] != trecho[j]) continue outer;
            return true;
        }
        return false;
    }
}
