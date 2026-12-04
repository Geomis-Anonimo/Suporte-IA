package dev.api.lembretes;

import dev.api.shared.core.port.UsuarioAtualPort;

/** Usuario "logado" nos testes do modulo. O teste troca o id para provar o isolamento entre usuarios. */
public class UsuarioDeTeste implements UsuarioAtualPort {
    private long id = 1;

    @Override
    public long id() { return id; }

    public void trocarPara(long novoId) { id = novoId; }
}
