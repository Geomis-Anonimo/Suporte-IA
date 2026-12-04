package dev.api.acesso.core;

import static org.assertj.core.api.Assertions.assertThat;

import dev.api.acesso.core.domain.EscadaDeEspera;
import dev.api.acesso.core.domain.Segredos;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class EscadaDeEsperaTest {
    private static final Instant T0 = Instant.parse("2026-12-05T12:00:00Z");

    private static EscadaDeEspera depoisDe(int erros) {
        EscadaDeEspera e = EscadaDeEspera.nova("conta:1");
        for (int i = 0; i < erros; i++) e = e.comErro(T0);
        return e;
    }

    @Test
    void cadaCincoErrosSobeUmDegrau() {
        assertThat(depoisDe(4).emEspera(T0)).isFalse();
        assertThat(depoisDe(5).esperaAte()).isEqualTo(T0.plus(Duration.ofMinutes(5)));
        assertThat(depoisDe(10).esperaAte()).isEqualTo(T0.plus(Duration.ofMinutes(30)));
        assertThat(depoisDe(15).esperaAte()).isEqualTo(T0.plus(Duration.ofHours(2)));
        assertThat(depoisDe(20).esperaAte()).isEqualTo(T0.plus(Duration.ofHours(24)));
        assertThat(depoisDe(25).esperaAte()).isEqualTo(T0.plus(Duration.ofDays(7)));
        assertThat(depoisDe(30).esperaAte()).isEqualTo(T0.plus(Duration.ofDays(7)));
    }

    @Test
    void alertaNoDecimoQuintoErroUmaVezSo() {
        assertThat(depoisDe(14).precisaAlertar()).isFalse();
        EscadaDeEspera quinze = depoisDe(15);
        assertThat(quinze.precisaAlertar()).isTrue();
        assertThat(quinze.comAlerta(T0).comErro(T0).precisaAlertar()).isFalse();
    }

    @Test
    void segredosSaoAleatoriosEComparadosEmTempoConstante() {
        assertThat(Segredos.novoToken()).hasSize(43).isNotEqualTo(Segredos.novoToken());
        assertThat(Segredos.novoTokenPessoal()).startsWith("pat_");
        assertThat(Segredos.novoCodigo()).matches("\\d{6}");
        assertThat(Segredos.hash("x")).hasSize(64);
        assertThat(Segredos.hashDoCodigo("desafio-a", "123456")).isNotEqualTo(Segredos.hashDoCodigo("desafio-b", "123456"));
        assertThat(Segredos.iguais("abc", "abc")).isTrue();
        assertThat(Segredos.iguais("abc", "abd")).isFalse();
        assertThat(Segredos.iguais("abc", null)).isFalse();
    }
}
