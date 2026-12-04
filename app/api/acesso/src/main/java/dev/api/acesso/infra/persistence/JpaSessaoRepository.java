package dev.api.acesso.infra.persistence;

import dev.api.acesso.core.application.port.SessaoRepository;
import dev.api.acesso.core.domain.Registros.AparelhoConfiavel;
import dev.api.acesso.core.domain.Registros.Sessao;
import dev.api.acesso.core.domain.Registros.TokenPessoal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Adaptador JPA da porta {@link SessaoRepository}. */
public class JpaSessaoRepository implements SessaoRepository {
    private final SessaoJpaRepository sessoes;
    private final AparelhoJpaRepository aparelhos;
    private final TokenPessoalJpaRepository tokens;

    public JpaSessaoRepository(SessaoJpaRepository sessoes, AparelhoJpaRepository aparelhos, TokenPessoalJpaRepository tokens) {
        this.sessoes = sessoes;
        this.aparelhos = aparelhos;
        this.tokens = tokens;
    }

    @Override
    public Sessao salvarSessao(Sessao sessao) { return sessoes.save(SessaoEntity.de(sessao)).paraDominio(); }

    @Override
    public Optional<Sessao> buscarSessao(String tokenHash) { return sessoes.findByTokenHash(tokenHash).map(SessaoEntity::paraDominio); }

    @Override
    public void renovarSessao(long id, Instant usoEm, Instant novaExpiracao) { sessoes.renovar(id, usoEm, novaExpiracao); }

    @Override
    public void apagarSessao(long id) { sessoes.deleteById(id); }

    @Override
    public boolean apagarSessaoDoUsuario(long id, long usuarioId) { return sessoes.apagarDoUsuario(id, usuarioId) > 0; }

    @Override
    public void apagarSessoesDoUsuario(long usuarioId) { sessoes.apagarTodasDoUsuario(usuarioId); }

    @Override
    public List<Sessao> listarSessoes(long usuarioId) {
        return sessoes.findByUsuarioIdOrderByUltimoUsoEmDesc(usuarioId).stream().map(SessaoEntity::paraDominio).toList();
    }

    @Override
    public AparelhoConfiavel salvarAparelho(AparelhoConfiavel aparelho) {
        return aparelhos.save(AparelhoEntity.de(aparelho)).paraDominio();
    }

    @Override
    public Optional<AparelhoConfiavel> buscarAparelho(String tokenHash) {
        return aparelhos.findByTokenHash(tokenHash).map(AparelhoEntity::paraDominio);
    }

    @Override
    public void marcarUsoDoAparelho(long id, Instant quando) { aparelhos.marcarUso(id, quando); }

    @Override
    public boolean apagarAparelhoDoUsuario(long id, long usuarioId) { return aparelhos.apagarDoUsuario(id, usuarioId) > 0; }

    @Override
    public void apagarAparelhosDoUsuario(long usuarioId) { aparelhos.apagarTodosDoUsuario(usuarioId); }

    @Override
    public List<AparelhoConfiavel> listarAparelhos(long usuarioId) {
        return aparelhos.findByUsuarioIdOrderByCriadoEmDesc(usuarioId).stream().map(AparelhoEntity::paraDominio).toList();
    }

    @Override
    public TokenPessoal salvarToken(TokenPessoal token) { return tokens.save(TokenPessoalEntity.de(token)).paraDominio(); }

    @Override
    public Optional<TokenPessoal> buscarToken(String tokenHash) {
        return tokens.findByTokenHash(tokenHash).map(TokenPessoalEntity::paraDominio);
    }

    @Override
    public void marcarUsoDoToken(long id, Instant quando) { tokens.marcarUso(id, quando); }

    @Override
    public boolean revogarTokenDoUsuario(long id, long usuarioId, Instant quando) {
        return tokens.revogarDoUsuario(id, usuarioId, quando) > 0;
    }

    @Override
    public void revogarTokensDoUsuario(long usuarioId, Instant quando) { tokens.revogarTodosDoUsuario(usuarioId, quando); }

    @Override
    public List<TokenPessoal> listarTokens(long usuarioId) {
        return tokens.findByUsuarioIdOrderByCriadoEmDesc(usuarioId).stream().map(TokenPessoalEntity::paraDominio).toList();
    }

    @Override
    public void apagarVencidos(Instant agora) {
        sessoes.apagarVencidas(agora);
        aparelhos.apagarVencidos(agora);
    }
}
