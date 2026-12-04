package dev.api.acesso.core.application.port;

import dev.api.acesso.core.domain.Registros.AparelhoConfiavel;
import dev.api.acesso.core.domain.Registros.Sessao;
import dev.api.acesso.core.domain.Registros.TokenPessoal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Credenciais emitidas: sessoes, aparelhos confiaveis e tokens pessoais (todas guardadas so como hash). */
public interface SessaoRepository {
    Sessao salvarSessao(Sessao sessao);

    Optional<Sessao> buscarSessao(String tokenHash);

    /** Registra o uso e empurra a expiracao por inatividade. */
    void renovarSessao(long id, Instant usoEm, Instant novaExpiracao);

    void apagarSessao(long id);

    boolean apagarSessaoDoUsuario(long id, long usuarioId);

    void apagarSessoesDoUsuario(long usuarioId);

    List<Sessao> listarSessoes(long usuarioId);

    AparelhoConfiavel salvarAparelho(AparelhoConfiavel aparelho);

    Optional<AparelhoConfiavel> buscarAparelho(String tokenHash);

    void marcarUsoDoAparelho(long id, Instant quando);

    boolean apagarAparelhoDoUsuario(long id, long usuarioId);

    void apagarAparelhosDoUsuario(long usuarioId);

    List<AparelhoConfiavel> listarAparelhos(long usuarioId);

    TokenPessoal salvarToken(TokenPessoal token);

    Optional<TokenPessoal> buscarToken(String tokenHash);

    void marcarUsoDoToken(long id, Instant quando);

    boolean revogarTokenDoUsuario(long id, long usuarioId, Instant quando);

    void revogarTokensDoUsuario(long usuarioId, Instant quando);

    List<TokenPessoal> listarTokens(long usuarioId);

    /** Limpeza diaria: sessoes e aparelhos vencidos. */
    void apagarVencidos(Instant agora);
}
