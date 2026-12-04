package dev.api.agente.infra.ia;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;

/** Cliente HTTP dos provedores: nunca segue redirecionamento (o endereco conferido e o que recebe) e tem tempo limite. */
final class ClienteHttp {
    private ClienteHttp() { }

    static ClientHttpRequestFactory fabrica() {
        HttpClient http = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(Duration.ofSeconds(90));
        return fabrica;
    }
}
