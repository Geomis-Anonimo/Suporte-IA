package dev.api.acesso;

import dev.api.acesso.core.application.port.EmailPort;
import dev.api.acesso.infra.config.AcessoConfig;
import dev.api.shared.core.port.NotificadorPort;
import dev.api.shared.core.port.RelogioPort;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

/** Liga o modulo de verdade (AcessoConfig) com relogio, e-mail e notificador controlados pelo teste. */
@TestConfiguration(proxyBeanMethods = false)
@Import({AcessoConfig.class, PostgresDeTeste.class})
public class BeansDeTeste {

    public static class RelogioDeTeste implements RelogioPort {
        private Instant agora = Instant.parse("2026-12-05T12:00:00Z");

        public Instant agora() { return agora; }

        public ZoneId fuso() { return ZoneId.of("America/Sao_Paulo"); }

        public void adiantar(Duration d) { agora = agora.plus(d); }
    }

    /** Guarda os e-mails em vez de enviar. */
    public static class EmailDeTeste implements EmailPort {
        public record Enviado(String para, String assunto, String texto) { }

        private static final Pattern CODIGO = Pattern.compile("\\b(\\d{6})\\b");
        public final List<Enviado> enviados = new ArrayList<>();

        @Override
        public void enviar(String para, String assunto, String texto) { enviados.add(new Enviado(para, assunto, texto)); }

        public String ultimoCodigo() {
            Matcher m = CODIGO.matcher(enviados.get(enviados.size() - 1).texto());
            if (!m.find()) throw new IllegalStateException("o ultimo e-mail nao tem codigo");
            return m.group(1);
        }
    }

    public static class NotificadorDeTeste implements NotificadorPort {
        public final List<String> mensagens = new ArrayList<>();

        @Override
        public void enviar(long usuarioId, String mensagem) { mensagens.add(mensagem); }
    }

    @Bean
    RelogioDeTeste relogio() { return new RelogioDeTeste(); }

    @Bean
    @Primary
    EmailDeTeste emailDeTeste() { return new EmailDeTeste(); }

    @Bean
    NotificadorDeTeste notificador() { return new NotificadorDeTeste(); }
}
