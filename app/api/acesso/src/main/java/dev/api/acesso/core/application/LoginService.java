package dev.api.acesso.core.application;

import dev.api.acesso.core.application.CredencialService.SessaoCriada;
import dev.api.acesso.core.application.port.CodificadorDeSenha;
import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.Evento;
import dev.api.acesso.core.domain.Finalidade;
import dev.api.acesso.core.domain.Usuario;
import dev.api.shared.core.port.RelogioPort;
import java.time.Instant;
import java.util.Optional;

/**
 * Login em dois passos: (1) e-mail + senha; (2) codigo de 6 digitos por e-mail, a nao ser num aparelho
 * confiavel. Qualquer falha responde a mesma mensagem generica ({@link AcessoNegadoException}).
 */
public class LoginService {

    /** Resultado do passo 1. */
    public sealed interface Resultado permits Entrou, CodigoEnviado { }

    /** Sessao criada. {@code aparelho}: token do aparelho confiavel, quando pedido no passo 2. */
    public record Entrou(String sessao, Instant expiraEm, String aparelho) implements Resultado { }

    /** Codigo enviado por e-mail; o {@code desafio} volta no passo 2 junto com o codigo. */
    public record CodigoEnviado(String desafio) implements Resultado { }

    /** Contexto da requisicao (vem do BFF; o IP so e aceito do BFF autenticado). */
    public record Origem(String ip, String userAgent, boolean pwa) { }

    private final UsuarioRepository usuarios;
    private final CodificadorDeSenha senhas;
    private final EscadaService escada;
    private final CodigoService codigos;
    private final CredencialService credenciais;
    private final Auditoria auditoria;
    private final RelogioPort relogio;

    public LoginService(UsuarioRepository usuarios, CodificadorDeSenha senhas, EscadaService escada, CodigoService codigos,
                        CredencialService credenciais, Auditoria auditoria, RelogioPort relogio) {
        this.usuarios = usuarios;
        this.senhas = senhas;
        this.escada = escada;
        this.codigos = codigos;
        this.credenciais = credenciais;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    public Resultado entrar(String email, String senha, String aparelho, Origem origem) {
        Optional<Usuario> achado = buscar(email);
        escada.verificarLiberado(achado.map(Usuario::id).orElse(null), origem.ip());
        if (achado.isEmpty() || !achado.get().podeEntrar()) {
            senhas.gastarTempo(senha == null ? "" : senha);
            escada.registrarErro(achado.orElse(null), origem.ip(), Evento.SENHA_ERRADA);
            throw new AcessoNegadoException();
        }
        Usuario usuario = achado.get();
        if (senha == null || !senhas.confere(senha, usuario.senhaHash())) {
            escada.registrarErro(usuario, origem.ip(), Evento.SENHA_ERRADA);
            throw new AcessoNegadoException();
        }
        if (credenciais.aparelhoConfiavel(aparelho, usuario.id())) return concluir(usuario, origem, true, null);
        return new CodigoEnviado(codigos.enviar(usuario, Finalidade.LOGIN));
    }

    public Entrou confirmarCodigo(String desafio, String codigo, boolean confiarAparelho, Origem origem) {
        Long dono = codigos.dono(desafio).orElse(null);
        escada.verificarLiberado(dono, origem.ip());
        CodigoService.Conferencia c = codigos.conferir(desafio, codigo, Finalidade.LOGIN);
        Usuario usuario = c.usuarioId() == null ? null : usuarios.buscarPorId(c.usuarioId()).orElse(null);
        if (!c.correto() || usuario == null || !usuario.podeEntrar()) {
            escada.registrarErro(usuario, origem.ip(), Evento.CODIGO_ERRADO);
            throw new AcessoNegadoException();
        }
        String aparelho = confiarAparelho ? credenciais.criarAparelho(usuario, origem.userAgent()) : null;
        return concluir(usuario, origem, aparelho != null, aparelho);
    }

    public void sair(String sessao) {
        credenciais.encerrarSessao(sessao);
    }

    private Entrou concluir(Usuario usuario, Origem origem, boolean aparelhoConfiavel, String novoAparelho) {
        escada.zerar(usuario.id(), origem.ip());
        SessaoCriada sessao = credenciais.criarSessao(usuario, origem.pwa() && aparelhoConfiavel, origem.ip(),
                origem.userAgent());
        usuarios.salvar(usuario.comUltimoAcesso(relogio.agora()));
        auditoria.registrar(usuario.id(), Evento.LOGIN_OK, origem.ip(), null);
        return new Entrou(sessao.token(), sessao.expiraEm(), novoAparelho);
    }

    private Optional<Usuario> buscar(String email) {
        try {
            return usuarios.buscarPorEmail(Usuario.normalizarEmail(email));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
