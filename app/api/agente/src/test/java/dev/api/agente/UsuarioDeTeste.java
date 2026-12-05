package dev.api.agente;

import dev.api.shared.core.port.ComoUsuarioPort;
import dev.api.shared.core.port.UsuarioAtualPort;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Usuario "logado" nos testes do modulo. O teste troca o id para provar o isolamento entre usuarios. Tambem faz o
 * papel do {@link ComoUsuarioPort} (bot): troca para o usuario durante a tarefa e volta depois.
 */
public class UsuarioDeTeste implements UsuarioAtualPort, ComoUsuarioPort {
    public static final String CREDENCIAL_DO_BOT = "Bearer sessao-curta-de-teste";

    private long id = 1;
    private final Set<Long> semAcesso = new HashSet<>();

    @Override
    public long id() { return id; }

    public void trocarPara(long novoId) { id = novoId; }

    /** Simula conta desativada/excluida: o bot nao roda nada como ela. */
    public void bloquear(long usuarioId) { semAcesso.add(usuarioId); }

    public void liberarTodos() { semAcesso.clear(); }

    @Override
    public <T> Optional<T> executar(long usuarioId, String canal, Function<String, T> tarefa) {
        if (semAcesso.contains(usuarioId)) return Optional.empty();
        long anterior = id;
        id = usuarioId;
        try {
            return Optional.ofNullable(tarefa.apply(CREDENCIAL_DO_BOT));
        } finally {
            id = anterior;
        }
    }
}
