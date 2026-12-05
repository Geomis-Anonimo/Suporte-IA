package dev.api.agente.core.application;

import dev.api.agente.core.application.port.WhatsappGateway;
import dev.api.agente.core.application.port.WhatsappGateway.Estado;
import dev.api.agente.core.application.port.WhatsappGateway.Grupo;
import dev.api.agente.core.application.port.WhatsappRepository;
import dev.api.agente.core.domain.ConfigWhatsapp;
import dev.api.agente.core.domain.Monitorado;
import dev.api.shared.core.DadosInvalidosException;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.port.UsuarioAtualPort;
import java.util.List;
import java.util.Optional;

/** WhatsApp do usuario da sessao: conexao por QR, grupo do Geomis, palavras-chave e monitorados (tela Canais). */
public class WhatsappService {
    static final int MAX_PALAVRAS = 1000;

    public record Situacao(Estado estado, String grupoGeomisJid, String grupoGeomisNome, String palavrasChave) { }

    /** Dados de um monitorado novo ou alterado; nulos ficam como estao (ou no padrao, ao criar). */
    public record DadosMonitorado(String jid, String nome, Monitorado.Tipo tipo, Monitorado.Modo modo, Boolean ativo) { }

    private final WhatsappGateway gateway;
    private final WhatsappRepository repo;
    private final UsuarioAtualPort usuario;
    private final RelogioPort relogio;

    public WhatsappService(WhatsappGateway gateway, WhatsappRepository repo, UsuarioAtualPort usuario, RelogioPort relogio) {
        this.gateway = gateway;
        this.repo = repo;
        this.usuario = usuario;
        this.relogio = relogio;
    }

    private String instancia() {
        return CanalWhatsapp.instancia(usuario.id());
    }

    public Situacao situacao() {
        ConfigWhatsapp c = repo.config();
        return new Situacao(gateway.estado(instancia()), c.grupoGeomisJid(), c.grupoGeomisNome(), c.palavrasChave());
    }

    /** QR code (data URL) para ler no celular; vazio se ja estiver conectado. */
    public Optional<String> conectar() {
        return gateway.conectar(instancia());
    }

    public void desconectar() {
        gateway.desconectar(instancia());
    }

    public List<Grupo> grupos() {
        if (gateway.estado(instancia()) != Estado.CONECTADO) throw new DadosInvalidosException("Conecte o WhatsApp primeiro");
        return gateway.grupos(instancia());
    }

    public void definirGrupoGeomis(String jid, String nome) {
        if (!Monitorado.grupo(jid)) throw new DadosInvalidosException("escolha um grupo do WhatsApp");
        String n = nome == null || nome.isBlank() ? "Geomis" : nome.strip();
        if (n.length() > 100) throw new DadosInvalidosException("nome passa de 100 caracteres");
        ConfigWhatsapp atual = repo.config();
        repo.salvarConfig(new ConfigWhatsapp(jid, n, atual.palavrasChave()));
    }

    public void definirPalavrasChave(String palavras) {
        String p = palavras == null ? "" : palavras.strip();
        if (p.length() > MAX_PALAVRAS) throw new DadosInvalidosException("palavras-chave passam de " + MAX_PALAVRAS + " caracteres");
        ConfigWhatsapp atual = repo.config();
        repo.salvarConfig(new ConfigWhatsapp(atual.grupoGeomisJid(), atual.grupoGeomisNome(), p));
    }

    public List<Monitorado> monitorados() {
        return repo.monitorados();
    }

    public Monitorado monitorar(DadosMonitorado d) {
        if (d.jid() != null && d.jid().equals(repo.config().grupoGeomisJid()))
            throw new DadosInvalidosException("o grupo do Geomis e para comandos; nao da para monitora-lo");
        return repo.salvar(new Monitorado(null, d.jid(), d.nome(), d.tipo(), d.modo(),
                d.ativo() == null || d.ativo(), relogio.agora()));
    }

    /** O jid nao muda (para trocar de chat, crie outro). */
    public Monitorado alterar(long id, DadosMonitorado d) {
        Monitorado m = repo.monitorado(id).orElseThrow(() -> new RecursoNaoEncontradoException("Monitorado " + id + " nao encontrado"));
        return repo.salvar(new Monitorado(m.id(), m.jid(), d.nome() == null ? m.nome() : d.nome(), m.tipo(),
                d.modo() == null ? m.modo() : d.modo(), d.ativo() == null ? m.ativo() : d.ativo(), m.criadoEm()));
    }

    public void remover(long id) {
        if (!repo.remover(id)) throw new RecursoNaoEncontradoException("Monitorado " + id + " nao encontrado");
    }
}
