package dev.api.shared.core.seguranca;

import static org.assertj.core.api.Assertions.assertThat;

import dev.api.shared.core.seguranca.DetectorDeSegredos.Achado;
import java.util.List;
import org.junit.jupiter.api.Test;

class DetectorDeSegredosTest {
    private final DetectorDeSegredos detector = new DetectorDeSegredos();

    // valores falsos, montados em pedacos para este arquivo nao parecer conter um segredo de verdade
    private static final String GITHUB = "ghp_" + "a".repeat(36);
    private static final String CHAVE = "sk-or-v1-" + "b1".repeat(20);
    private static final String WEBHOOK = "https://discord.com/api/webhooks/123456789/" + "c".repeat(40);
    private static final String BOT_DISCORD = "M" + "d".repeat(25) + "." + "e".repeat(6) + "." + "f".repeat(38);

    @Test
    void achaTokensDeFormatoConhecidoComTipoELinha() {
        String texto = "# Ata\nsem segredo aqui\ntoken: " + GITHUB + "\nchave=" + CHAVE + "\n" + WEBHOOK + "\nbot " + BOT_DISCORD;

        assertThat(detector.detectar(texto)).containsExactly(new Achado("TOKEN_GITHUB", 3), new Achado("CHAVE_API", 4),
                new Achado("WEBHOOK_DISCORD", 5), new Achado("TOKEN_DISCORD", 6));
    }

    @Test
    void textoComumNaoEAcusado() {
        String texto = """
                # Reunião de alinhamento
                Variável DISCORD_BOT_TOKEN fica no .env; a senha do banco está no cofre.
                Arquivo Notificador.java e o pacote dev.api.agente.infra.discord.BotDiscord.
                Commit 3f9c2a7e1b4d, UUID 123e4567-e89b-12d3-a456-426614174000, rota /api/sk-relatorios.
                """;
        assertThat(detector.detectar(texto)).isEmpty();
    }

    @Test
    void descricaoNuncaTrazOValor() {
        List<Achado> achados = detector.detectar("x " + GITHUB);
        String descricao = DetectorDeSegredos.descrever(achados);

        assertThat(descricao).isEqualTo("TOKEN_GITHUB na linha 1").doesNotContain(GITHUB);
    }
}
