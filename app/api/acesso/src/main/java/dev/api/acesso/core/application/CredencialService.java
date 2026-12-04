package dev.api.acesso.core.application;

import dev.api.acesso.core.application.port.SessaoRepository;
import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.Papel;
import dev.api.acesso.core.domain.Registros.AparelhoConfiavel;
import dev.api.acesso.core.domain.Registros.Sessao;
import dev.api.acesso.core.domain.Registros.TokenPessoal;
import dev.api.acesso.core.domain.Segredos;
import dev.api.acesso.core.domain.Usuario;
import dev.api.shared.core.DadosInvalidosException;
import dev.api.shared.core.port.RelogioPort;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Credenciais emitidas pela api: sessoes de login, aparelhos confiaveis e tokens pessoais. O valor de cada uma
 * so existe na resposta que a entrega; no banco fica o SHA-256. Tudo e revogavel na hora (nao e JWT).
 */
public class CredencialService {
    /** Sem uso por 30 minutos no navegador, a sessao vence. */
    public static final Duration INATIVIDADE_NAVEGADOR = Duration.ofMinutes(30);
    /** Na PWA instalada, em aparelho confiavel, 7 dias. */
    public static final Duration INATIVIDADE_PWA = Duration.ofDays(7);
    /** Mesmo com uso, a sessao vence de vez depois de 30 dias (novo login). */
    public static final Duration VIDA_MAXIMA_SESSAO = Duration.ofDays(30);
    public static final Duration VALIDADE_APARELHO = Duration.ofDays(30);
    public static final int MAX_DIAS_TOKEN = 90;
    /** Uso so e gravado de minuto em minuto (evita uma escrita no banco a cada requisicao). */
    private static final Duration INTERVALO_DE_USO = Duration.ofMinutes(1);

    public record SessaoCriada(String token, Instant expiraEm) { }

    public record TokenCriado(TokenPessoal token, String valor) { }

    /** Quem fez a requisicao e como se autenticou. {@code viaSessao} = false quando veio por token pessoal. */
    public record Autenticado(long usuarioId, Papel papel, boolean viaSessao) { }

    private final SessaoRepository repo;
    private final UsuarioRepository usuarios;
    private final RelogioPort relogio;

    public CredencialService(SessaoRepository repo, UsuarioRepository usuarios, RelogioPort relogio) {
        this.repo = repo;
        this.usuarios = usuarios;
        this.relogio = relogio;
    }

    public SessaoCriada criarSessao(Usuario usuario, boolean pwaConfiavel, String ip, String userAgent) {
        Instant agora = relogio.agora();
        Duration inatividade = pwaConfiavel ? INATIVIDADE_PWA : INATIVIDADE_NAVEGADOR;
        String token = Segredos.novoToken();
        Sessao sessao = repo.salvarSessao(new Sessao(null, usuario.id(), Segredos.hash(token), agora, agora,
                agora.plus(inatividade), agora.plus(VIDA_MAXIMA_SESSAO), inatividade, ip, curto(userAgent)));
        return new SessaoCriada(token, sessao.expiraEm());
    }

    public String criarAparelho(Usuario usuario, String userAgent) {
        Instant agora = relogio.agora();
        String token = Segredos.novoToken();
        repo.salvarAparelho(new AparelhoConfiavel(null, usuario.id(), Segredos.hash(token), curto(userAgent), agora,
                agora.plus(VALIDADE_APARELHO), agora));
        return token;
    }

    /** O token de aparelho e valido e e deste usuario? Se for, registra o uso. */
    public boolean aparelhoConfiavel(String token, long usuarioId) {
        if (token == null || token.isBlank()) return false;
        Instant agora = relogio.agora();
        Optional<AparelhoConfiavel> aparelho = repo.buscarAparelho(Segredos.hash(token))
                .filter(a -> a.usuarioId() == usuarioId && a.valido(agora));
        aparelho.ifPresent(a -> repo.marcarUsoDoAparelho(a.id(), agora));
        return aparelho.isPresent();
    }

    /** Valida o "Bearer" de uma requisicao: sessao de login ou token pessoal (prefixo pat_). */
    public Optional<Autenticado> autenticar(String bearer) {
        if (bearer == null || bearer.isBlank() || bearer.length() > 200) return Optional.empty();
        Instant agora = relogio.agora();
        String hash = Segredos.hash(bearer);
        if (bearer.startsWith(Segredos.PREFIXO_TOKEN_PESSOAL)) {
            return repo.buscarToken(hash).filter(t -> t.valido(agora)).flatMap(t -> {
                if (passouIntervalo(t.ultimoUsoEm(), agora)) repo.marcarUsoDoToken(t.id(), agora);
                return autenticado(t.usuarioId(), false);
            });
        }
        return repo.buscarSessao(hash).filter(s -> s.valida(agora)).flatMap(s -> {
            if (passouIntervalo(s.ultimoUsoEm(), agora)) repo.renovarSessao(s.id(), agora, agora.plus(s.inatividade()));
            return autenticado(s.usuarioId(), true);
        });
    }

    public void encerrarSessao(String token) {
        if (token == null || token.isBlank()) return;
        repo.buscarSessao(Segredos.hash(token)).ifPresent(s -> repo.apagarSessao(s.id()));
    }

    /** Encerra tudo do usuario: sessoes, aparelhos confiaveis e tokens pessoais (troca de senha, exclusao, admin). */
    public void encerrarTudo(long usuarioId) {
        repo.apagarSessoesDoUsuario(usuarioId);
        repo.apagarAparelhosDoUsuario(usuarioId);
        repo.revogarTokensDoUsuario(usuarioId, relogio.agora());
    }

    public TokenCriado criarToken(long usuarioId, String nome, int dias) {
        if (nome == null || nome.isBlank() || nome.strip().length() > 60)
            throw new DadosInvalidosException("nome do token e obrigatorio (ate 60 caracteres)");
        if (dias < 1 || dias > MAX_DIAS_TOKEN)
            throw new DadosInvalidosException("validade do token deve ficar entre 1 e " + MAX_DIAS_TOKEN + " dias");
        Instant agora = relogio.agora();
        String valor = Segredos.novoTokenPessoal();
        String prefixo = valor.substring(0, Segredos.PREFIXO_TOKEN_PESSOAL.length() + 6);
        TokenPessoal token = repo.salvarToken(new TokenPessoal(null, usuarioId, nome.strip(), prefixo, Segredos.hash(valor),
                agora, agora.plus(Duration.ofDays(dias)), null, null));
        return new TokenCriado(token, valor);
    }

    public List<Sessao> sessoes(long usuarioId) { return repo.listarSessoes(usuarioId); }

    public boolean encerrarSessao(long sessaoId, long usuarioId) { return repo.apagarSessaoDoUsuario(sessaoId, usuarioId); }

    public List<AparelhoConfiavel> aparelhos(long usuarioId) { return repo.listarAparelhos(usuarioId); }

    public boolean esquecerAparelho(long id, long usuarioId) { return repo.apagarAparelhoDoUsuario(id, usuarioId); }

    public List<TokenPessoal> tokens(long usuarioId) { return repo.listarTokens(usuarioId); }

    public boolean revogarToken(long id, long usuarioId) { return repo.revogarTokenDoUsuario(id, usuarioId, relogio.agora()); }

    /**
     * So conta ativa e nao excluida continua autenticada: desativar ou excluir corta o acesso na hora.
     * (A senha e exigida ao criar a sessao; o token pessoal e criado pelo proprio dono ou por comando com acesso ao banco.)
     */
    private Optional<Autenticado> autenticado(long usuarioId, boolean viaSessao) {
        return usuarios.buscarPorId(usuarioId).filter(u -> u.ativo() && u.excluidoEm() == null)
                .map(u -> new Autenticado(u.id(), u.papel(), viaSessao));
    }

    private static boolean passouIntervalo(Instant ultimoUso, Instant agora) {
        return ultimoUso == null || !agora.isBefore(ultimoUso.plus(INTERVALO_DE_USO));
    }

    private static String curto(String texto) {
        if (texto == null) return null;
        return texto.length() > 200 ? texto.substring(0, 200) : texto;
    }
}
