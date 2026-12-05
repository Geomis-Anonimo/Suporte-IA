package dev.api.agente.core.application;

import dev.api.agente.core.application.port.CifraPort.CifraIndisponivelException;
import dev.api.agente.core.application.port.VinculoDiscordRepository;
import dev.api.agente.core.application.protecao.ProtecaoDeSaida;
import dev.api.agente.core.domain.Conversa;
import dev.api.shared.core.ConflitoException;
import dev.api.shared.core.DadosInvalidosException;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.ComoUsuarioPort;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Mensagens que chegam por DM ao bot. Quem nao vinculou a conta so pode mandar "vincular CODIGO"; o resto e ignorado
 * (sem resposta, para nao confirmar que o bot existe). Quem vinculou conversa com o Geomis como se estivesse na PWA,
 * na conversa mais recente do canal DISCORD. A resposta passa de novo pelo detector de segredos: o Discord e um
 * terceiro, entao nada que pareca segredo sai por ele (spec §8.1, "restauracao por destino").
 */
public class AtendimentoDiscord {
    private static final Logger LOG = Logger.getLogger(AtendimentoDiscord.class.getName());
    private static final Pattern VINCULAR = Pattern.compile("^\\s*vincular\\s+(\\S+)\\s*$", Pattern.CASE_INSENSITIVE);
    static final String CANAL = "DISCORD";
    static final int MAX_AVISO_CITADO = 500;

    private final DiscordService discord;
    private final VinculoDiscordRepository vinculos;
    private final ComoUsuarioPort comoUsuario;
    private final ConversaService conversas;
    private final SegredosDoUsuario segredos;
    private final ProtecaoDeSaida protecao;
    private final Set<Long> respondendo = ConcurrentHashMap.newKeySet();

    public AtendimentoDiscord(DiscordService discord, VinculoDiscordRepository vinculos, ComoUsuarioPort comoUsuario,
                              ConversaService conversas, SegredosDoUsuario segredos, ProtecaoDeSaida protecao) {
        this.discord = discord;
        this.vinculos = vinculos;
        this.comoUsuario = comoUsuario;
        this.conversas = conversas;
        this.segredos = segredos;
        this.protecao = protecao;
    }

    /**
     * @param avisoRespondido texto da mensagem do bot a que a pessoa respondeu ("Responder" no Discord), ou nulo
     * @return o que responder; vazio = nao responder nada
     */
    public Optional<String> receber(String discordId, String texto, String avisoRespondido) {
        if (texto == null || texto.isBlank()) return Optional.empty();
        Optional<Long> usuario = vinculos.usuarioDoDiscord(discordId);
        if (usuario.isEmpty()) return tentarVincular(discordId, texto);

        long usuarioId = usuario.get();
        if (!respondendo.add(usuarioId)) return Optional.of("Ainda estou respondendo a sua mensagem anterior. Um instante.");
        try {
            return comoUsuario.executar(usuarioId, "Discord", credencial -> conversar(texto.strip(), avisoRespondido, credencial));
        } finally {
            respondendo.remove(usuarioId);
        }
    }

    private Optional<String> tentarVincular(String discordId, String texto) {
        Matcher m = VINCULAR.matcher(texto);
        if (!m.matches()) {
            LOG.info("Mensagem de um ID do Discord nao vinculado: ignorada");
            return Optional.empty();
        }
        return Optional.of(discord.vincular(discordId, m.group(1)).isPresent()
                ? "Pronto, Discord vinculado à sua conta do Geomis. Pode conversar comigo por aqui. "
                  + "Para começar uma conversa do zero, mande \"nova\"."
                : "Código inválido ou vencido. Gere outro no Perfil da PWA (vale 10 minutos).");
    }

    private String conversar(String texto, String avisoRespondido, String credencial) {
        try {
            if (texto.toLowerCase(Locale.ROOT).equals("nova")) {
                conversas.criar(CANAL);
                return "Nova conversa começada.";
            }
            Conversa conversa = conversas.listar().stream().filter(c -> CANAL.equals(c.canal())).findFirst()
                    .orElseGet(() -> conversas.criar(CANAL));
            var resultado = conversas.enviar(conversa.id(), comContexto(texto, avisoRespondido), credencial);
            StringBuilder resposta = new StringBuilder();
            for (ConversaService.Acao a : resultado.acoes()) {
                resposta.append(a.ok() ? "🔧 " : "⚠️ ").append(a.ferramenta()).append('\n');
            }
            resposta.append(resultado.resposta().mensagem().texto());
            return mascarar(resposta.toString());
        } catch (DadosInvalidosException | ConflitoException | RecursoNaoEncontradoException | LimiteDeUsoException
                 | ErroDoProvedorException | SegredoNoEnvioException | CifraIndisponivelException e) {
            return "⚠️ " + e.getMessage();
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Falha ao responder pelo Discord: " + e.getClass().getSimpleName());
            return "⚠️ Não consegui responder agora. Tente de novo em instantes.";
        }
    }

    /** O aviso citado e do proprio bot (dados da pessoa), entra como contexto, entre aspas e encurtado. */
    static String comContexto(String texto, String avisoRespondido) {
        if (avisoRespondido == null || avisoRespondido.isBlank()) return texto;
        String aviso = avisoRespondido.strip();
        if (aviso.length() > MAX_AVISO_CITADO) aviso = aviso.substring(0, MAX_AVISO_CITADO) + "…";
        return "(Respondendo a este aviso seu: \"" + aviso.replace('"', '\'') + "\")\n" + texto;
    }

    private String mascarar(String texto) {
        return protecao.mascarar(List.of(texto), segredos.valores()).textos().get(0);
    }
}
