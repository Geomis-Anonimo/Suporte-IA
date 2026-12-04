package dev.api.agente.core.application.port;

import dev.api.agente.core.application.port.ModeloIA.Mensagem;
import dev.api.agente.core.domain.Conversa;
import dev.api.agente.core.domain.MensagemGravada;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Conversas e mensagens do usuario da sessao (o adaptador filtra tudo pelo dono). */
public interface ConversaRepository {

    Conversa criar(String canal, Instant quando);

    Optional<Conversa> buscar(long id);

    /** Mais recentes primeiro. */
    List<Conversa> listar(int limite);

    void definirTitulo(long id, String titulo);

    /** Grava a mensagem e marca a conversa como atualizada. */
    MensagemGravada adicionar(long conversaId, Mensagem mensagem, Instant quando);

    /** As {@code limite} mensagens mais recentes antes de {@code antesDeId} (nulo = as ultimas), em ordem cronologica. */
    List<MensagemGravada> mensagens(long conversaId, Long antesDeId, int limite);
}
