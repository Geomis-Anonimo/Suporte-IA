package dev.api.acesso.infra.web;

import dev.api.acesso.core.application.CredencialService;
import dev.api.acesso.core.application.CredencialService.Autenticado;
import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.Usuario;
import dev.api.shared.core.port.ComoUsuarioPort;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Roda a tarefa como o usuario: uma sessao curta so para ela (as ferramentas do agente chamam a api com esse
 * Authorization) e o mesmo contexto de seguranca de uma requisicao (o isolamento por usuario continua valendo).
 * A sessao e apagada e o contexto limpo no fim, mesmo com erro.
 */
public class ComoUsuarioNaSessao implements ComoUsuarioPort {
    private final UsuarioRepository usuarios;
    private final CredencialService credenciais;

    public ComoUsuarioNaSessao(UsuarioRepository usuarios, CredencialService credenciais) {
        this.usuarios = usuarios;
        this.credenciais = credenciais;
    }

    @Override
    public <T> Optional<T> executar(long usuarioId, String canal, Function<String, T> tarefa) {
        Optional<Usuario> conta = usuarios.buscarPorId(usuarioId).filter(Usuario::podeEntrar);
        if (conta.isEmpty()) return Optional.empty();
        Usuario usuario = conta.get();
        String token = credenciais.criarSessao(usuario, false, null, "Canal " + canal).token();
        try {
            SecurityContextHolder.getContext().setAuthentication(
                    FiltroDeAutenticacao.autenticacao(new Autenticado(usuario.id(), usuario.papel(), false)));
            return Optional.ofNullable(tarefa.apply("Bearer " + token));
        } finally {
            SecurityContextHolder.clearContext();
            credenciais.encerrarSessao(token);
        }
    }
}
