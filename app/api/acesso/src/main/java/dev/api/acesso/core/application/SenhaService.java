package dev.api.acesso.core.application;

import dev.api.acesso.core.application.port.CodificadorDeSenha;
import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.Evento;
import dev.api.acesso.core.domain.Finalidade;
import dev.api.acesso.core.domain.PoliticaDeSenha;
import dev.api.acesso.core.domain.Segredos;
import dev.api.acesso.core.domain.Usuario;
import dev.api.shared.core.DadosInvalidosException;
import java.util.Optional;

/**
 * Primeiro acesso, recuperacao e troca de senha. A senha nunca passa pelo admin nem por arquivo: o proprio
 * usuario a define com um codigo recebido por e-mail. Definir ou trocar a senha encerra sessoes, aparelhos
 * confiaveis e tokens pessoais.
 */
public class SenhaService {
    private final UsuarioRepository usuarios;
    private final CodificadorDeSenha senhas;
    private final CodigoService codigos;
    private final EscadaService escada;
    private final CredencialService credenciais;
    private final Auditoria auditoria;

    public SenhaService(UsuarioRepository usuarios, CodificadorDeSenha senhas, CodigoService codigos, EscadaService escada,
                        CredencialService credenciais, Auditoria auditoria) {
        this.usuarios = usuarios;
        this.senhas = senhas;
        this.codigos = codigos;
        this.escada = escada;
        this.credenciais = credenciais;
        this.auditoria = auditoria;
    }

    /**
     * Envia o codigo para definir a senha. Sempre devolve um desafio, exista ou nao o e-mail (o falso nunca
     * confere): a resposta e igual para todos, "se o e-mail existir, enviamos um codigo".
     */
    public String pedirCodigo(String email, String ip) {
        Optional<Usuario> usuario = buscar(email).filter(u -> u.ativo() && u.excluidoEm() == null);
        if (usuario.isEmpty()) return Segredos.novoToken();
        try {
            escada.verificarLiberado(usuario.get().id(), ip);
            return codigos.enviar(usuario.get(), Finalidade.DEFINIR_SENHA);
        } catch (AcessoNegadoException | LimiteDeCodigoException e) {
            return Segredos.novoToken();
        }
    }

    public void definirComCodigo(String desafio, String codigo, String novaSenha, String ip) {
        PoliticaDeSenha.validar(novaSenha);
        escada.verificarLiberado(codigos.dono(desafio).orElse(null), ip);
        CodigoService.Conferencia c = codigos.conferir(desafio, codigo, Finalidade.DEFINIR_SENHA);
        Usuario usuario = c.usuarioId() == null ? null : usuarios.buscarPorId(c.usuarioId()).orElse(null);
        if (!c.correto() || usuario == null || !usuario.ativo() || usuario.excluidoEm() != null) {
            escada.registrarErro(usuario, ip, Evento.CODIGO_ERRADO);
            throw new AcessoNegadoException();
        }
        gravar(usuario, novaSenha);
        escada.zerar(usuario.id(), ip);
        auditoria.registrar(usuario.id(), Evento.SENHA_DEFINIDA, ip, null);
    }

    /** Troca pelo proprio usuario logado (com a senha atual). Encerra todas as sessoes, inclusive a atual. */
    public void trocar(long usuarioId, String senhaAtual, String novaSenha, String ip) {
        Usuario usuario = usuarios.buscarPorId(usuarioId).orElseThrow(AcessoNegadoException::new);
        conferirSenha(usuario, senhaAtual, ip);
        PoliticaDeSenha.validar(novaSenha);
        gravar(usuario, novaSenha);
        auditoria.registrar(usuarioId, Evento.SENHA_TROCADA, ip, null);
    }

    /** Confirma a senha atual antes de uma acao critica; erro conta na escada da conta. */
    public void conferirSenha(Usuario usuario, String senha, String ip) {
        if (senha == null || usuario.senhaHash() == null || !senhas.confere(senha, usuario.senhaHash())) {
            escada.registrarErro(usuario, ip, Evento.SENHA_ERRADA);
            throw new DadosInvalidosException("senha atual incorreta");
        }
    }

    private void gravar(Usuario usuario, String novaSenha) {
        usuarios.salvar(usuario.comSenha(senhas.codificar(novaSenha)));
        credenciais.encerrarTudo(usuario.id());
    }

    private Optional<Usuario> buscar(String email) {
        try {
            return usuarios.buscarPorEmail(Usuario.normalizarEmail(email));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
