package dev.api.docs.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.api.docs.core.domain.Caminho;
import dev.api.docs.core.domain.Documento;
import dev.api.docs.core.domain.TipoAnexo;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class DocumentoTest {
    private static final Instant AGORA = Instant.parse("2026-12-04T12:00:00Z");
    private static final Caminho CAMINHO = Caminho.de("guardian/projects/mp/reunioes/2026-11-20-virada.md");

    @Test
    void tituloEOPrimeiroCabecalhoOuONomeDoArquivo() {
        assertThat(Documento.nova(CAMINHO, "﻿# Virada do Mercado Pago\n\n## Pauta", null, AGORA).titulo())
                .isEqualTo("Virada do Mercado Pago");
        assertThat(Documento.nova(CAMINHO, "texto sem titulo\n## so subtitulo", null, AGORA).titulo())
                .isEqualTo("2026-11-20-virada");
    }

    @Test
    void edicaoSobeAVersaoERecalculaOTitulo() {
        Documento v1 = Documento.nova(CAMINHO, "# Antes", List.of("Daily", "daily", " gmud "), AGORA);
        Documento v2 = v1.editada(CAMINHO, "# Depois", v1.tags(), AGORA.plusSeconds(60));

        assertThat(v1.versao()).isEqualTo(1);
        assertThat(v1.tags()).containsExactly("daily", "gmud");
        assertThat(v2.versao()).isEqualTo(2);
        assertThat(v2.titulo()).isEqualTo("Depois");
        assertThat(v2.criadoEm()).isEqualTo(AGORA);
    }

    @Test
    void conteudoAcimaDe1MbERecusado() {
        String grande = "a".repeat(Documento.MAX_BYTES + 1);
        assertThatThrownBy(() -> Documento.nova(CAMINHO, grande, null, AGORA)).hasMessageContaining("1 MB");
    }

    @Test
    void anexoSoPassaSeOConteudoConfereComAExtensao() {
        byte[] pdf = "%PDF-1.7 resto".getBytes(StandardCharsets.US_ASCII);
        byte[] executavel = {'M', 'Z', (byte) 0x90, 0};

        assertThat(TipoAnexo.daExtensao("ata.PDF").conteudoConfere(pdf)).isTrue();
        assertThat(TipoAnexo.daExtensao("ata.pdf").conteudoConfere(executavel)).isFalse();
        assertThat(TipoAnexo.daExtensao("notas.txt").conteudoConfere(executavel)).isFalse();
        assertThat(TipoAnexo.daExtensao("notas.txt").conteudoConfere("olá".getBytes(StandardCharsets.UTF_8))).isTrue();
        assertThatThrownBy(() -> TipoAnexo.daExtensao("virus.exe")).hasMessageContaining("nao aceito");
    }
}
