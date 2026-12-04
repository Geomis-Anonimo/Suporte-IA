package dev.api.acesso.core.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Escada de espera contra forca bruta, contada por conta e por IP (cada um uma {@code chave}).
 * <pre>
 *   5 erros seguidos  -> 5 minutos        15 -> 2 horas + alerta
 *   10                -> 30 minutos       20 -> 24 horas
 *   25 ou mais (a cada 5) -> 1 semana
 * </pre>
 * Durante a espera a tentativa e recusada sem conferir a senha e nao sobe a escada.
 */
public record EscadaDeEspera(String chave, int errosSeguidos, Instant esperaAte, Instant alertaEnviadoEm) {

    public static final int ERROS_PARA_ALERTA = 15;

    public static EscadaDeEspera nova(String chave) {
        return new EscadaDeEspera(chave, 0, null, null);
    }

    public static String chaveConta(long usuarioId) {
        return "conta:" + usuarioId;
    }

    public static String chaveIp(String ip) {
        return "ip:" + ip;
    }

    public boolean emEspera(Instant agora) {
        return esperaAte != null && agora.isBefore(esperaAte);
    }

    /** Mais um erro: a cada 5 seguidos, comeca uma espera maior. */
    public EscadaDeEspera comErro(Instant agora) {
        int erros = errosSeguidos + 1;
        Instant ate = espera(erros).map(agora::plus).orElse(esperaAte);
        return new EscadaDeEspera(chave, erros, ate, alertaEnviadoEm);
    }

    /** Chegou agora ao degrau do alerta e o alerta ainda nao saiu. */
    public boolean precisaAlertar() {
        return errosSeguidos >= ERROS_PARA_ALERTA && alertaEnviadoEm == null;
    }

    public EscadaDeEspera comAlerta(Instant quando) {
        return new EscadaDeEspera(chave, errosSeguidos, esperaAte, quando);
    }

    static Optional<Duration> espera(int erros) {
        if (erros <= 0 || erros % 5 != 0) return Optional.empty();
        return Optional.of(switch (erros) {
            case 5 -> Duration.ofMinutes(5);
            case 10 -> Duration.ofMinutes(30);
            case 15 -> Duration.ofHours(2);
            case 20 -> Duration.ofHours(24);
            default -> Duration.ofDays(7);
        });
    }
}
