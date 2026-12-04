package dev.api.acesso.core.application;

import dev.api.acesso.core.application.port.AcessoLogRepository;
import dev.api.acesso.core.application.port.EmailPort;
import dev.api.acesso.core.application.port.IpBloqueadoRepository;
import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.Evento;
import dev.api.acesso.core.domain.Papel;
import dev.api.acesso.core.domain.Registros.IpBloqueado;
import dev.api.acesso.core.domain.Registros.RegistroAcesso;
import dev.api.acesso.core.domain.Usuario;
import dev.api.shared.core.ConflitoException;
import dev.api.shared.core.DadosInvalidosException;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.RelogioPort;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Administracao de contas (so ADMIN, so com sessao de login). O admin administra contas, nao le os dados delas,
 * e nunca define nem ve a senha de ninguem. Travas: o admin nao se desativa nem se rebaixa, e sempre sobra pelo
 * menos um ADMIN ativo.
 */
public class AdminService {
    private static final Pattern IP = Pattern.compile("[0-9A-Fa-f:.]{2,45}");

    public record DadosUsuario(String nome, String email, Papel papel, Boolean ativo, Boolean usaChaveDoAdmin) { }

    private final UsuarioRepository usuarios;
    private final CredencialService credenciais;
    private final EscadaService escada;
    private final IpBloqueadoRepository ips;
    private final AcessoLogRepository log;
    private final EmailPort email;
    private final Auditoria auditoria;
    private final RelogioPort relogio;
    private final String enderecoDoApp;

    public AdminService(UsuarioRepository usuarios, CredencialService credenciais, EscadaService escada,
                        IpBloqueadoRepository ips, AcessoLogRepository log, EmailPort email, Auditoria auditoria,
                        RelogioPort relogio, String enderecoDoApp) {
        this.usuarios = usuarios;
        this.credenciais = credenciais;
        this.escada = escada;
        this.ips = ips;
        this.log = log;
        this.email = email;
        this.auditoria = auditoria;
        this.relogio = relogio;
        this.enderecoDoApp = enderecoDoApp;
    }

    public List<Usuario> listar() {
        return usuarios.listar();
    }

    /** Cria a conta sem senha e manda o e-mail de boas-vindas (a pessoa define a senha no primeiro acesso). */
    public Usuario criar(long adminId, DadosUsuario d) {
        String emailNormalizado = Usuario.normalizarEmail(d.email());
        if (usuarios.buscarPorEmail(emailNormalizado).isPresent())
            throw new ConflitoException("Ja existe uma conta com esse e-mail");
        Usuario novo = usuarios.salvar(new Usuario(null, d.nome(), emailNormalizado, null,
                d.papel() == null ? Papel.USUARIO : d.papel(), true, Boolean.TRUE.equals(d.usaChaveDoAdmin()),
                relogio.agora(), null, null));
        auditoria.registrar(adminId, Evento.USUARIO_CRIADO, null, "usuario " + novo.id());
        email.enviar(novo.email(), "Sua conta no Geomis",
                "Ola, " + novo.nome() + "! Uma conta no Geomis foi criada para voce.\n\n"
                        + "Para definir sua senha, acesse " + enderecoDoApp + " , escolha \"Primeiro acesso\" e informe "
                        + "este e-mail. Voce recebera um codigo de 6 digitos.\n");
        return novo;
    }

    public Usuario alterar(long adminId, long id, DadosUsuario d) {
        Usuario atual = obter(id);
        Papel papel = d.papel() == null ? atual.papel() : d.papel();
        boolean ativo = d.ativo() == null ? atual.ativo() : d.ativo();
        boolean chave = d.usaChaveDoAdmin() == null ? atual.usaChaveDoAdmin() : d.usaChaveDoAdmin();
        if (id == adminId && (!ativo || papel != Papel.ADMIN))
            throw new ConflitoException("Voce nao pode se desativar nem tirar o proprio papel de ADMIN");
        boolean deixaDeSerAdminAtivo = atual.admin() && atual.ativo() && (!ativo || papel != Papel.ADMIN);
        if (deixaDeSerAdminAtivo && usuarios.contarAdminsAtivos() <= 1)
            throw new ConflitoException("O sistema precisa de pelo menos um ADMIN ativo");
        Usuario alterado = usuarios.salvar(atual.comDados(d.nome() == null ? atual.nome() : d.nome(), papel, ativo, chave));
        if (!ativo) credenciais.encerrarTudo(id);
        auditoria.registrar(adminId, Evento.USUARIO_ALTERADO, null, "usuario " + id);
        return alterado;
    }

    public void zerarEscada(long adminId, long id) {
        obter(id);
        escada.zerar(id, null);
        auditoria.registrar(adminId, Evento.ESCADA_ZERADA, null, "usuario " + id);
    }

    public void encerrarSessoes(long adminId, long id) {
        obter(id);
        credenciais.encerrarTudo(id);
        auditoria.registrar(adminId, Evento.SESSOES_ENCERRADAS, null, "usuario " + id);
    }

    public List<RegistroAcesso> log(long id, int limite) {
        obter(id);
        return log.listar(id, Math.min(Math.max(limite, 1), 500));
    }

    public List<IpBloqueado> ipsBloqueados() {
        return ips.listar();
    }

    public void bloquearIp(long adminId, String ip, String motivo) {
        if (ip == null || !IP.matcher(ip).matches()) throw new DadosInvalidosException("ip invalido");
        String m = motivo == null || motivo.isBlank() ? "bloqueado pelo admin" : motivo.strip();
        if (m.length() > 300) throw new DadosInvalidosException("motivo passa de 300 caracteres");
        ips.bloquear(new IpBloqueado(ip, m, relogio.agora(), adminId));
        auditoria.registrar(adminId, Evento.IP_BLOQUEIO_MANUAL, ip, null);
    }

    public void liberarIp(long adminId, String ip) {
        if (!ips.liberar(ip)) throw new RecursoNaoEncontradoException("IP nao esta bloqueado");
        escada.zerar(null, ip);
        auditoria.registrar(adminId, Evento.IP_LIBERADO, ip, null);
    }

    private Usuario obter(long id) {
        return usuarios.buscarPorId(id).orElseThrow(() -> new RecursoNaoEncontradoException("Usuario " + id + " nao encontrado"));
    }
}
