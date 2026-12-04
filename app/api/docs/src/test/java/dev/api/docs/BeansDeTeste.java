package dev.api.docs;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.api.docs.infra.config.DocsConfig;
import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.seguranca.DetectorDeSegredos;
import java.time.Instant;
import java.time.ZoneId;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * Liga o modulo de verdade (DocsConfig: servicos e adaptadores, com as transacoes do Spring) nos testes JPA.
 * Os beans que viriam do shared sao montados aqui; o relogio e controlado pelo teste.
 */
@TestConfiguration(proxyBeanMethods = false)
@Import({DocsConfig.class, PostgresDeTeste.class})
public class BeansDeTeste {

    /** Relogio que o teste pode adiantar. */
    public static class RelogioDeTeste implements RelogioPort {
        private Instant agora = Instant.parse("2026-12-04T12:00:00Z");

        public Instant agora() { return agora; }

        public ZoneId fuso() { return ZoneId.of("America/Sao_Paulo"); }

        public void adiantarSegundos(long s) { agora = agora.plusSeconds(s); }
    }

    @Bean
    RelogioDeTeste relogio() { return new RelogioDeTeste(); }

    @Bean
    DetectorDeSegredos detectorDeSegredos() { return new DetectorDeSegredos(); }

    @Bean
    UsuarioDeTeste usuarioDeTeste() { return new UsuarioDeTeste(); }

    @Bean
    ObjectMapper objectMapper() { return new ObjectMapper(); }
}
