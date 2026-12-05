package dev.api.agente.core.application;

import dev.api.agente.core.application.port.WhatsappGateway;
import dev.api.agente.core.application.port.WhatsappRepository;
import dev.api.agente.core.application.protecao.ProtecaoDeSaida;
import dev.api.agente.core.domain.ConfigWhatsapp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * O que o Geomis manda no WhatsApp: sempre no grupo do Geomis do usuario, sempre com o prefixo {@link #PREFIXO} e
 * sempre mascarado (o WhatsApp e um terceiro). Guarda por 24 h os ids enviados: como e o mesmo numero, as mensagens
 * do Geomis voltam pelo webhook como "enviadas por mim", e o prefixo e esses ids evitam que ele responda a si mesmo.
 */
public class CanalWhatsapp {
    public static final String PREFIXO = "[geomis] ";
    private static final String PREFIXO_INSTANCIA = "geomis-";
    private static final Pattern INSTANCIA = Pattern.compile("^geomis-(\\d{1,18})$");
    static final Duration MEMORIA_ENVIADAS = Duration.ofHours(24);

    private final WhatsappGateway gateway;
    private final WhatsappRepository repo;
    private final ProtecaoDeSaida protecao;
    private final Supplier<Instant> agora;
    private final Map<String, Instant> enviadas = new ConcurrentHashMap<>();

    public CanalWhatsapp(WhatsappGateway gateway, WhatsappRepository repo, ProtecaoDeSaida protecao, Supplier<Instant> agora) {
        this.gateway = gateway;
        this.repo = repo;
        this.protecao = protecao;
        this.agora = agora;
    }

    /** Nome da instancia na Evolution (interno, nunca vem de fora). */
    public static String instancia(long usuarioId) {
        return PREFIXO_INSTANCIA + usuarioId;
    }

    /** Dono de uma instancia; vazio se o nome nao for de uma instancia do Geomis. */
    public static Optional<Long> usuarioDa(String instancia) {
        Matcher m = INSTANCIA.matcher(instancia == null ? "" : instancia);
        return m.matches() ? Optional.of(Long.parseLong(m.group(1))) : Optional.empty();
    }

    /**
     * Envia ao grupo do Geomis do usuario.
     *
     * @throws WhatsappGateway.WhatsappIndisponivelException sem grupo escolhido, desconectado ou falha no envio
     */
    public void enviarAoGrupo(long usuarioId, String texto) {
        ConfigWhatsapp config = repo.configDe(usuarioId);
        if (config.grupoGeomisJid() == null) throw new WhatsappGateway.WhatsappIndisponivelException("grupo do Geomis nao escolhido");
        String instancia = instancia(usuarioId);
        if (gateway.estado(instancia) != WhatsappGateway.Estado.CONECTADO)
            throw new WhatsappGateway.WhatsappIndisponivelException("WhatsApp desconectado");
        // so padroes: o texto e da propria pessoa, mas passa pelos servidores do WhatsApp
        String seguro = protecao.mascarar(List.of(texto), List.of()).textos().get(0);
        String id = gateway.enviarTexto(instancia, config.grupoGeomisJid(), PREFIXO + seguro);
        lembrar(id);
    }

    /** A mensagem que chegou foi enviada pelo proprio Geomis? */
    public boolean doGeomis(String idMensagem, String texto) {
        return (idMensagem != null && enviadas.containsKey(idMensagem)) || (texto != null && texto.startsWith(PREFIXO.strip()));
    }

    private void lembrar(String id) {
        if (id == null || id.isBlank()) return;
        Instant limite = agora.get().minus(MEMORIA_ENVIADAS);
        enviadas.values().removeIf(quando -> quando.isBefore(limite));
        enviadas.put(id, agora.get());
    }
}
