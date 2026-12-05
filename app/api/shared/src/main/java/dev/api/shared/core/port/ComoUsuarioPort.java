package dev.api.shared.core.port;

import java.util.Optional;
import java.util.function.Function;

/**
 * Para canais que nao passam pelo login HTTP (bot do Discord): roda uma tarefa como o usuario, com o mesmo
 * isolamento de uma requisicao. A tarefa recebe um cabecalho Authorization temporario (para as ferramentas do agente),
 * que deixa de valer assim que ela termina.
 */
public interface ComoUsuarioPort {

    /** Vazio se a conta nao puder entrar (inativa, excluida ou sem senha): nesse caso a tarefa nem roda. */
    <T> Optional<T> executar(long usuarioId, String canal, Function<String, T> tarefa);
}
