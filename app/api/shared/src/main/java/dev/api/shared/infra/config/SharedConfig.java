package dev.api.shared.infra.config;

import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.seguranca.DetectorDeSegredos;
import java.time.Instant;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Adaptadores compartilhados por todos os modulos: relogio/fuso e detector de segredos. */
@Configuration
public class SharedConfig {

    @Bean
    RelogioPort relogio(@Value("${api.fuso}") String fuso) {
        ZoneId zona = ZoneId.of(fuso);
        return new RelogioPort() {
            public Instant agora() { return Instant.now(); }
            public ZoneId fuso() { return zona; }
        };
    }

    @Bean
    DetectorDeSegredos detectorDeSegredos() {
        return new DetectorDeSegredos();
    }
}
