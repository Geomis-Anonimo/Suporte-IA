package dev.api.acesso.core.application;

import dev.api.acesso.core.application.CredencialService.TokenCriado;
import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.Evento;
import dev.api.acesso.core.domain.Usuario;
import dev.api.shared.core.ConflitoException;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.RelogioPort;

/** A propria conta: dados, token pessoal e exclusao (logica). Acoes criticas pedem a senha atual. */
public class ContaService {
    private final UsuarioRepository usuarios;
    private final SenhaService senhas;
    private final CredencialService credenciais;
    private final Auditoria auditoria;
    private final RelogioPort relogio;

    public ContaService(UsuarioRepository usuarios, SenhaService senhas, CredencialService credenciais, Auditoria auditoria,
                        RelogioPort relogio) {
        this.usuarios = usuarios;
        this.senhas = senhas;
        this.credenciais = credenciais;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    public Usuario dados(long usuarioId) {
        return usuarios.buscarPorId(usuarioId).orElseThrow(() -> new RecursoNaoEncontradoException("Conta nao encontrada"));
    }

    public TokenCriado criarToken(long usuarioId, String senhaAtual, String nome, int dias, String ip) {
        senhas.conferirSenha(dados(usuarioId), senhaAtual, ip);
        TokenCriado criado = credenciais.criarToken(usuarioId, nome, dias);
        auditoria.registrar(usuarioId, Evento.TOKEN_CRIADO, ip, criado.token().prefixo());
        return criado;
    }

    public void revogarToken(long usuarioId, long tokenId, String ip) {
        if (!credenciais.revogarToken(tokenId, usuarioId)) throw new RecursoNaoEncontradoException("Token nao encontrado");
        auditoria.registrar(usuarioId, Evento.TOKEN_REVOGADO, ip, String.valueOf(tokenId));
    }

    /**
     * Exclusao logica (LGPD): a conta para de entrar e some das telas, mas os dados continuam guardados; o admin
     * pode reativar. O ultimo ADMIN ativo nao pode se excluir.
     */
    public void excluir(long usuarioId, String senhaAtual, String ip) {
        Usuario usuario = dados(usuarioId);
        senhas.conferirSenha(usuario, senhaAtual, ip);
        if (usuario.admin() && usuarios.contarAdminsAtivos() <= 1)
            throw new ConflitoException("O ultimo administrador ativo nao pode excluir a propria conta");
        usuarios.salvar(usuario.excluido(relogio.agora()));
        credenciais.encerrarTudo(usuarioId);
        auditoria.registrar(usuarioId, Evento.CONTA_EXCLUIDA, ip, null);
    }
}
