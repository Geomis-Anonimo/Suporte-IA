package dev.api.agente.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.api.agente.core.application.port.VinculoDiscordRepository;
import dev.api.agente.core.application.protecao.ProtecaoDeSaida;
import dev.api.agente.infra.discord.BotDiscordJda;
import dev.api.shared.core.port.NotificadorPort.NotificacaoException;
import dev.api.shared.core.seguranca.DetectorDeSegredos;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** O adaptador sem conexao: desligado sem token e quebra de mensagem no limite do Discord. */
class BotDiscordJdaTest {

    private static final VinculoDiscordRepository SEM_VINCULOS = new VinculoDiscordRepository() {
        public Optional<String> discordDoUsuarioAtual() { return Optional.empty(); }
        public void guardarCodigo(String codigoHash, Instant expiraEm) { }
        public boolean desvincular() { return false; }
        public Optional<Long> usuarioDoDiscord(String discordId) { return Optional.empty(); }
        public Optional<String> discordDo(long usuarioId) { return Optional.of("123"); }
        public Optional<Long> vincular(String codigoHash, String discordId, Instant agora) { return Optional.empty(); }
    };

    @Test
    void semTokenFicaDesligadoEOAvisoFalhaComOMotivo() {
        var bot = new BotDiscordJda("", () -> null, SEM_VINCULOS, new ProtecaoDeSaida(new DetectorDeSegredos()));
        bot.ligar();

        assertThat(bot.nome()).isEmpty();
        assertThatThrownBy(() -> bot.enviar(1, "oi")).isInstanceOf(NotificacaoException.class).hasMessageContaining("desligado");
        bot.desligar();
    }

    @Test
    void quebraNoLimiteDoDiscordDePreferenciaEmFimDeLinha() {
        String linha = "x".repeat(1500) + "\n";
        var partes = BotDiscordJda.partes(linha + linha + "fim");

        assertThat(partes).hasSize(2).allSatisfy(p -> assertThat(p.length()).isLessThanOrEqualTo(2000));
        assertThat(partes.get(0)).isEqualTo("x".repeat(1500)); // cortou no fim da linha, nao no meio
        assertThat(partes.get(1)).endsWith("\nfim");
        assertThat(BotDiscordJda.partes("y".repeat(4500))).extracting(String::length).containsExactly(2000, 2000, 500);
    }
}
