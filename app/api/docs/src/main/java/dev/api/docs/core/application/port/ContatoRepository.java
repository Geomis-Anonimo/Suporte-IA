package dev.api.docs.core.application.port;

import dev.api.docs.core.domain.Contato;
import java.util.List;
import java.util.Optional;

public interface ContatoRepository {

    /** Insere (id nulo) ou atualiza. */
    Contato salvar(Contato contato);

    Optional<Contato> buscarPorId(long id);

    /** @param grupo nulo = todos. Ordenado por grupo e nome. */
    List<Contato> listar(String grupo);

    /** Ja existe esse e-mail no grupo (sem diferenciar maiusculas), fora o contato {@code ignorarId}? */
    boolean existeEmail(String grupo, String email, Long ignorarId);

    boolean remover(long id);
}
