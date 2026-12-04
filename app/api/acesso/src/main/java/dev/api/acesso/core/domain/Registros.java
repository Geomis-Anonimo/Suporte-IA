package dev.api.acesso.core.domain;

import java.time.Duration;
import java.time.Instant;

/** Registros simples do modulo (sem regra propria alem da validade). */
public final class Registros {
    private Registros() { }

    /** Sessao de login. {@code inatividade}: 30 min no navegador; 7 dias na PWA instalada em aparelho confiavel. */
    public record Sessao(Long id, long usuarioId, String tokenHash, Instant criadaEm, Instant ultimoUsoEm, Instant expiraEm,
                         Instant expiraDeVezEm, Duration inatividade, String ip, String userAgent) {
        public boolean valida(Instant agora) {
            return agora.isBefore(expiraEm) && agora.isBefore(expiraDeVezEm);
        }
    }

    public record AparelhoConfiavel(Long id, long usuarioId, String tokenHash, String nome, Instant criadoEm,
                                    Instant expiraEm, Instant ultimoUsoEm) {
        public boolean valido(Instant agora) {
            return agora.isBefore(expiraEm);
        }
    }

    public record TokenPessoal(Long id, long usuarioId, String nome, String prefixo, String tokenHash, Instant criadoEm,
                               Instant expiraEm, Instant ultimoUsoEm, Instant revogadoEm) {
        public boolean valido(Instant agora) {
            return revogadoEm == null && agora.isBefore(expiraEm);
        }
    }

    public record CodigoVerificacao(Long id, long usuarioId, Finalidade finalidade, String desafioHash, String codigoHash,
                                    Instant expiraEm, int tentativas, Instant usadoEm, Instant criadoEm) {
        public static final int MAX_TENTATIVAS = 5;

        public boolean utilizavel(Instant agora) {
            return usadoEm == null && tentativas < MAX_TENTATIVAS && agora.isBefore(expiraEm);
        }
    }

    public record IpBloqueado(String ip, String motivo, Instant bloqueadoEm, Long bloqueadoPor) { }

    public record RegistroAcesso(Long id, Long usuarioId, Evento evento, String ip, String detalhe, Instant quando) { }
}
