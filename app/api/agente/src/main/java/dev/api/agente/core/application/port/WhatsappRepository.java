package dev.api.agente.core.application.port;

import dev.api.agente.core.domain.ConfigWhatsapp;
import dev.api.agente.core.domain.Monitorado;
import java.util.List;
import java.util.Optional;

/**
 * Configuracao e monitorados do WhatsApp. Os metodos sem {@code usuarioId} sao do usuario da sessao; os com
 * {@code usuarioId} sao da entrada do webhook (processo do sistema, que so sabe de qual instancia veio).
 */
public interface WhatsappRepository {

    ConfigWhatsapp config();

    void salvarConfig(ConfigWhatsapp config);

    List<Monitorado> monitorados();

    Optional<Monitorado> monitorado(long id);

    /** Insere (id nulo) ou atualiza. Um jid so pode aparecer uma vez por usuario. */
    Monitorado salvar(Monitorado monitorado);

    boolean remover(long id);

    /** Sistema: configuracao de um usuario (padrao se nunca configurou). */
    ConfigWhatsapp configDe(long usuarioId);

    /** Sistema: monitorado ativo daquele chat, se houver. */
    Optional<Monitorado> monitoradoAtivoDe(long usuarioId, String jid);
}
