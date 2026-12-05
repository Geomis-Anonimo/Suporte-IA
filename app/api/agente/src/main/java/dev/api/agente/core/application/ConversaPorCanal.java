package dev.api.agente.core.application;

import dev.api.agente.core.application.port.CifraPort.CifraIndisponivelException;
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

/**
 * Conversa com o Geomis vinda de um canal externo (Discord, WhatsApp), ja sabendo quem e o dono. Roda como o
 * usuario (sessao curta para as ferramentas), continua a conversa mais recente daquele canal ("nova" comeca outra),
 * responde uma mensagem por vez por usuario e passa a resposta de novo pelo detector de segredos: o canal e um
 * terceiro, entao nada que pareca segredo sai por ele (spec §8.1, "restauracao por destino").
 */
public class ConversaPorCanal {
    private static final Logger LOG = Logger.getLogger(ConversaPorCanal.class.getName());
    static final int MAX_CITACAO = 500;

    private final ComoUsuarioPort comoUsuario;
    private final ConversaService conversas;
    private final SegredosDoUsuario segredos;
    private final ProtecaoDeSaida protecao;
    private final Set<Long> respondendo = ConcurrentHashMap.newKeySet();

    public ConversaPorCanal(ComoUsuarioPort comoUsuario, ConversaService conversas, SegredosDoUsuario segredos,
                            ProtecaoDeSaida protecao) {
        this.comoUsuario = comoUsuario;
        this.conversas = conversas;
        this.segredos = segredos;
        this.protecao = protecao;
    }

    /**
     * @param canal    DISCORD ou WHATSAPP
     * @param citacao  texto de um aviso do proprio Geomis a que a pessoa respondeu, ou nulo
     * @return a resposta ja mascarada; vazio se a conta nao pode entrar (inativa, excluida, sem senha)
     */
    public Optional<String> responder(long usuarioId, String canal, String texto, String citacao) {
        if (!respondendo.add(usuarioId)) return Optional.of("Ainda estou respondendo a sua mensagem anterior. Um instante.");
        try {
            return comoUsuario.executar(usuarioId, canal, credencial -> conversar(canal, texto.strip(), citacao, credencial));
        } finally {
            respondendo.remove(usuarioId);
        }
    }

    private String conversar(String canal, String texto, String citacao, String credencial) {
        try {
            if (texto.toLowerCase(Locale.ROOT).equals("nova")) {
                conversas.criar(canal);
                return "Nova conversa começada.";
            }
            Conversa conversa = conversas.listar().stream().filter(c -> canal.equals(c.canal())).findFirst()
                    .orElseGet(() -> conversas.criar(canal));
            var resultado = conversas.enviar(conversa.id(), comCitacao(texto, citacao), credencial);
            StringBuilder resposta = new StringBuilder();
            for (ConversaService.Acao a : resultado.acoes()) {
                resposta.append(a.ok() ? "🔧 " : "⚠️ ").append(a.ferramenta()).append('\n');
            }
            resposta.append(resultado.resposta().mensagem().texto());
            return protecao.mascarar(List.of(resposta.toString()), segredos.valores()).textos().get(0);
        } catch (DadosInvalidosException | ConflitoException | RecursoNaoEncontradoException | LimiteDeUsoException
                 | ErroDoProvedorException | SegredoNoEnvioException | CifraIndisponivelException e) {
            return "⚠️ " + e.getMessage();
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Falha ao responder pelo canal " + canal + ": " + e.getClass().getSimpleName());
            return "⚠️ Não consegui responder agora. Tente de novo em instantes.";
        }
    }

    /** O aviso citado e do proprio Geomis (dados da pessoa): entra como contexto, entre aspas e encurtado. */
    static String comCitacao(String texto, String citacao) {
        if (citacao == null || citacao.isBlank()) return texto;
        String aviso = citacao.strip();
        if (aviso.length() > MAX_CITACAO) aviso = aviso.substring(0, MAX_CITACAO) + "…";
        return "(Respondendo a este aviso seu: \"" + aviso.replace('"', '\'') + "\")\n" + texto;
    }
}
