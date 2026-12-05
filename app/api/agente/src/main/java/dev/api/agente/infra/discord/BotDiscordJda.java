package dev.api.agente.infra.discord;

import dev.api.agente.core.application.AtendimentoDiscord;
import dev.api.agente.core.application.port.BotDiscord;
import dev.api.agente.core.application.port.VinculoDiscordRepository;
import dev.api.agente.core.application.protecao.ProtecaoDeSaida;
import dev.api.shared.core.port.NotificadorPort;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.requests.GatewayIntent;

/**
 * O bot do Discord (JDA). So conexao de saida com o Gateway e so a intent de DMs: o bot nao le servidores. Cada DM
 * vai para o {@link AtendimentoDiscord} numa fila pequena (o Gateway nunca espera a IA); os avisos saem por DM para
 * quem vinculou a conta. Sem DISCORD_BOT_TOKEN, fica desligado e os avisos falham com o motivo. O token nunca vai
 * para log.
 */
public class BotDiscordJda extends ListenerAdapter implements BotDiscord, NotificadorPort {
    private static final Logger LOG = Logger.getLogger(BotDiscordJda.class.getName());
    static final int LIMITE_MENSAGEM = 2000;
    static final int MAX_TEXTO_RECEBIDO = 4000;

    private final String token;
    private final Supplier<AtendimentoDiscord> atendimento;
    private final VinculoDiscordRepository vinculos;
    private final ProtecaoDeSaida protecao;
    // 2 respostas ao mesmo tempo, ate 20 na fila; alem disso a mensagem e descartada (protege a api de enxurrada)
    private final ThreadPoolExecutor fila = new ThreadPoolExecutor(2, 2, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(20), new ThreadPoolExecutor.DiscardPolicy());
    private volatile JDA jda;

    /** {@code atendimento} e buscado so quando chega mensagem (evita ciclo entre beans: ele usa o notificador). */
    public BotDiscordJda(String token, Supplier<AtendimentoDiscord> atendimento, VinculoDiscordRepository vinculos,
                         ProtecaoDeSaida protecao) {
        this.token = token == null ? "" : token.strip();
        this.atendimento = atendimento;
        this.vinculos = vinculos;
        this.protecao = protecao;
    }

    public void ligar() {
        if (token.isEmpty()) {
            LOG.info("Bot do Discord desligado (DISCORD_BOT_TOKEN vazio)");
            return;
        }
        try {
            jda = JDABuilder.createLight(token, EnumSet.of(GatewayIntent.DIRECT_MESSAGES)).addEventListeners(this).build();
        } catch (RuntimeException e) {
            LOG.warning("Bot do Discord nao conectou: " + e.getClass().getSimpleName());
        }
    }

    public void desligar() {
        fila.shutdownNow();
        if (jda != null) jda.shutdown();
    }

    @Override
    public Optional<String> nome() {
        JDA atual = jda;
        if (atual == null || atual.getStatus() != JDA.Status.CONNECTED) return Optional.empty();
        return Optional.of(atual.getSelfUser().getName());
    }

    @Override
    public void onMessageReceived(MessageReceivedEvent evento) {
        if (evento.getAuthor().isBot() || !evento.isFromType(ChannelType.PRIVATE)) return;
        Message mensagem = evento.getMessage();
        String texto = mensagem.getContentRaw();
        if (texto.length() > MAX_TEXTO_RECEBIDO) {
            mensagem.reply("Mensagem longa demais (máximo " + MAX_TEXTO_RECEBIDO + " caracteres).").queue();
            return;
        }
        Message citada = mensagem.getReferencedMessage();
        String aviso = citada != null && citada.getAuthor().equals(evento.getJDA().getSelfUser()) ? citada.getContentRaw() : null;
        String discordId = evento.getAuthor().getId();
        fila.execute(() -> {
            try {
                evento.getChannel().sendTyping().queue();
                atendimento.get().receber(discordId, texto, aviso)
                        .ifPresent(resposta -> partes(resposta).forEach(p -> evento.getChannel().sendMessage(p).queue()));
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "Falha ao tratar DM do Discord: " + e.getClass().getSimpleName());
            }
        });
    }

    /** Aviso por DM. Bloqueia ate o Discord confirmar (chamado pelo agendador, fora do Gateway). */
    @Override
    public void enviar(long usuarioId, String mensagem) throws NotificacaoException {
        JDA atual = jda;
        if (atual == null) throw new NotificacaoException("bot do Discord desligado");
        String discordId = vinculos.discordDo(usuarioId)
                .orElseThrow(() -> new NotificacaoException("usuario " + usuarioId + " sem Discord vinculado"));
        // so padroes: o aviso e da propria pessoa, mas o Discord e um terceiro
        String texto = protecao.mascarar(List.of(mensagem), List.of()).textos().get(0);
        try {
            var canal = atual.retrieveUserById(discordId).flatMap(User::openPrivateChannel).complete();
            for (String parte : partes(texto)) canal.sendMessage(parte).complete();
        } catch (RuntimeException e) {
            throw new NotificacaoException("Falha ao enviar pelo Discord: " + e.getClass().getSimpleName(), e);
        }
    }

    /** Quebra no limite do Discord, de preferencia em fim de linha. */
    public static List<String> partes(String texto) {
        List<String> partes = new ArrayList<>();
        String resto = texto;
        while (resto.length() > LIMITE_MENSAGEM) {
            int corte = resto.lastIndexOf('\n', LIMITE_MENSAGEM);
            if (corte < LIMITE_MENSAGEM / 2) corte = LIMITE_MENSAGEM;
            partes.add(resto.substring(0, corte));
            resto = resto.substring(corte).stripLeading();
        }
        if (!resto.isBlank()) partes.add(resto);
        return partes;
    }
}
