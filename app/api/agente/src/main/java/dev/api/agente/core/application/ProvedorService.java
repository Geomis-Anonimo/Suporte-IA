package dev.api.agente.core.application;

import dev.api.agente.core.application.port.CatalogoDeModelos;
import dev.api.agente.core.application.port.CatalogoDeModelos.ModeloDisponivel;
import dev.api.agente.core.application.port.CifraPort;
import dev.api.agente.core.application.port.ModeloIA;
import dev.api.agente.core.application.port.ModeloIA.Conexao;
import dev.api.agente.core.application.port.ProvedorRepository;
import dev.api.agente.core.application.port.UsoRepository;
import dev.api.agente.core.application.port.VerificadorDeEndereco;
import dev.api.agente.core.domain.ProvedorIA;
import dev.api.agente.core.domain.TipoProvedor;
import dev.api.shared.core.ConflitoException;
import dev.api.shared.core.DadosInvalidosException;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.port.UsuarioAtualPort;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Provedores de IA do usuario: cadastro, chave (cifrada), ativo, teste e lista de modelos. A chave nunca volta
 * para fora (so os 4 ultimos caracteres) e trocar o endereco de um provedor apaga a chave dele.
 */
public class ProvedorService {

    public record DadosProvedor(TipoProvedor tipo, String nome, String urlBase, String modelo, Integer limiteChamadasDia) { }

    /** Resultado do "Testar". {@code uso}/{@code limite} so no OpenRouter (US$). */
    public record ResultadoTeste(boolean ok, String detalhe, java.math.BigDecimal uso, java.math.BigDecimal limite) { }

    private final ProvedorRepository repo;
    private final CifraPort cifra;
    private final VerificadorDeEndereco verificador;
    private final ModeloIA modelo;
    private final CatalogoDeModelos catalogo;
    private final UsoRepository uso;
    private final UsuarioAtualPort usuario;
    private final RelogioPort relogio;

    public ProvedorService(ProvedorRepository repo, CifraPort cifra, VerificadorDeEndereco verificador, ModeloIA modelo,
                           CatalogoDeModelos catalogo, UsoRepository uso, UsuarioAtualPort usuario, RelogioPort relogio) {
        this.repo = repo;
        this.cifra = cifra;
        this.verificador = verificador;
        this.modelo = modelo;
        this.catalogo = catalogo;
        this.uso = uso;
        this.usuario = usuario;
        this.relogio = relogio;
    }

    public List<ProvedorIA> listar() {
        return repo.listar();
    }

    public ProvedorIA obter(long id) {
        return repo.buscarPorId(id).orElseThrow(() -> new RecursoNaoEncontradoException("Provedor " + id + " nao encontrado"));
    }

    public Optional<Long> ativo() {
        return repo.ativo();
    }

    /** Provedor ativo pronto para conversar (com modelo e chave), ou erro claro do que falta configurar. */
    public ProvedorIA ativoParaConversar() {
        ProvedorIA p = repo.ativo().flatMap(repo::buscarPorId)
                .orElseThrow(() -> new DadosInvalidosException("Escolha um provedor de IA ativo na tela Conexao"));
        if (p.modelo() == null) throw new DadosInvalidosException("Escolha o modelo do provedor ativo na tela Conexao");
        if (!p.temChave()) throw new DadosInvalidosException("Cadastre a chave do provedor ativo na tela Conexao");
        return p;
    }

    public ProvedorIA criar(DadosProvedor d) {
        var agora = relogio.agora();
        var novo = new ProvedorIA(null, d.tipo(), d.nome(), d.urlBase(), d.modelo(), null, d.limiteChamadasDia(), null, null,
                agora, agora);
        verificarEndereco(novo);
        if (repo.existeNome(novo.nome(), null)) throw new ConflitoException("Ja existe um provedor chamado " + novo.nome());
        return repo.salvar(novo);
    }

    /** Mudar o endereco apaga a chave: a chave de um servico nunca e enviada a outro sem querer. */
    public ProvedorIA atualizar(long id, DadosProvedor d) {
        ProvedorIA atual = obter(id);
        if (d.tipo() != null && d.tipo() != atual.tipo()) throw new DadosInvalidosException("o tipo do provedor nao muda");
        var novo = new ProvedorIA(id, atual.tipo(), d.nome() == null ? atual.nome() : d.nome(),
                d.urlBase() == null ? atual.urlBase() : d.urlBase(), d.modelo(), atual.chaveFinal(),
                d.limiteChamadasDia(), atual.ultimoTesteEm(), atual.ultimoTesteOk(), atual.criadoEm(), relogio.agora());
        verificarEndereco(novo);
        if (repo.existeNome(novo.nome(), id)) throw new ConflitoException("Ja existe um provedor chamado " + novo.nome());
        ProvedorIA salvo = repo.salvar(novo);
        if (!Objects.equals(novo.urlBase(), atual.urlBase()) && atual.temChave()) {
            repo.gravarChave(id, null, null);
            return obter(id);
        }
        return salvo;
    }

    public void remover(long id) {
        if (!repo.remover(id)) throw new RecursoNaoEncontradoException("Provedor " + id + " nao encontrado");
    }

    public ProvedorIA definirChave(long id, String chave) {
        ProvedorIA p = obter(id);
        String valor = chave == null ? "" : chave.strip();
        if (valor.length() < 8 || valor.length() > 500 || valor.chars().anyMatch(Character::isWhitespace))
            throw new DadosInvalidosException("chave invalida (8 a 500 caracteres, sem espacos)");
        if (!p.tipo().chaveCombina(valor))
            throw new DadosInvalidosException("essa chave nao parece do " + p.tipo().rotulo()
                    + " (a dele comeca com " + p.tipo().prefixoChave() + ")");
        repo.gravarChave(id, cifra.cifrar(valor, contexto()), valor.substring(valor.length() - 4));
        return obter(id);
    }

    public ProvedorIA removerChave(long id) {
        obter(id);
        repo.gravarChave(id, null, null);
        return obter(id);
    }

    public void ativar(long id) {
        obter(id);
        repo.definirAtivo(id, relogio.agora());
    }

    /** OpenRouter: confere a chave e mostra uso/limite. Os demais: mandam "responda ok" pelo proxy de saida. */
    public ResultadoTeste testar(long id) {
        ProvedorIA p = obter(id);
        Conexao conexao = conexao(p);
        ResultadoTeste r;
        try {
            if (p.tipo() == TipoProvedor.OPENROUTER) {
                var u = catalogo.usoDaChave(conexao);
                r = new ResultadoTeste(true, "Conectado", u.uso(), u.limite());
            } else {
                if (p.modelo() == null) throw new DadosInvalidosException("defina o modelo antes de testar");
                contarChamada(p);
                modelo.responder(conexao, List.of(new ModeloIA.Mensagem(ModeloIA.Papel.USUARIO, "Responda apenas: ok")),
                        List.of(), 10);
                r = new ResultadoTeste(true, "Conectado", null, null);
            }
        } catch (ErroDoProvedorException e) {
            r = new ResultadoTeste(false, e.getMessage(), null, null);
        }
        repo.registrarTeste(id, r.ok(), relogio.agora());
        return r;
    }

    public List<ModeloDisponivel> modelos(long id) {
        ProvedorIA p = obter(id);
        if (!p.tipo().nativo()) throw new DadosInvalidosException("o provedor personalizado nao tem lista de modelos");
        return catalogo.modelos(conexao(p));
    }

    /** Monta a conexao com a chave decifrada (so em memoria) e confere o endereco de novo (DNS pode ter mudado). */
    Conexao conexao(ProvedorIA p) {
        byte[] cifrada = repo.chaveCifrada(p.id()).orElseThrow(() -> new DadosInvalidosException("provedor sem chave"));
        verificarEndereco(p);
        return new Conexao(p.id(), p.tipo(), p.urlBase(), cifra.decifrar(cifrada, contexto()), p.modelo());
    }

    /** Limite diario opcional do provedor (cada passo do agente conta uma chamada). */
    void contarChamada(ProvedorIA p) {
        LocalDate hoje = LocalDate.ofInstant(relogio.agora(), relogio.fuso());
        if (p.limiteChamadasDia() != null && uso.chamadas(p.id(), hoje) >= p.limiteChamadasDia())
            throw new LimiteDeUsoException("Limite de " + p.limiteChamadasDia() + " chamadas por dia atingido neste provedor");
        uso.registrarChamada(p.id(), hoje);
    }

    private void verificarEndereco(ProvedorIA p) {
        if (!p.tipo().nativo()) verificador.verificar(p.urlBase());
    }

    private String contexto() {
        return "usuario:" + usuario.id();
    }
}
