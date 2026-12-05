package dev.api.lembretes.core.application.port;

import dev.api.lembretes.core.domain.Lembrete;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Lembretes do usuario da sessao. As excecoes sao {@link #buscarComDisparoAte} e {@link #atualizarAgenda}: usados so
 * pelo agendador (processo do sistema, sem usuario), varrem os lembretes de todos.
 */
public interface LembreteRepository {
    /** Insere (id nulo) ou atualiza. Devolve o lembrete com id. */
    Lembrete salvar(Lembrete lembrete);

    Optional<Lembrete> buscarPorId(long id);

    List<Lembrete> listar(Boolean ativo);

    /** Agendador (todos os usuarios): ativos cujo proximo disparo e menor ou igual a {@code limite}. */
    List<Vencido> buscarComDisparoAte(Instant limite);

    /** Lembrete vencido e o dono dele (para quem vai o aviso). */
    record Vencido(long usuarioId, Lembrete lembrete) { }

    /** Agendador (todos os usuarios): grava so a proxima ocorrencia e se continua ativo. */
    void atualizarAgenda(Lembrete lembrete);

    boolean remover(long id);
}
