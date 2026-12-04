package dev.api.agente.infra.persistence;

import dev.api.agente.core.application.port.ProvedorRepository;
import dev.api.agente.core.application.port.UsoRepository;
import dev.api.agente.core.domain.ProvedorIA;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.port.UsuarioAtualPort;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Adaptador JPA das portas {@link ProvedorRepository} e {@link UsoRepository}, sempre restrito ao usuario da sessao. */
public class JpaProvedorRepository implements ProvedorRepository, UsoRepository {
    private final ProvedorJpaRepository jpa;
    private final UsuarioAtualPort usuario;
    private final RelogioPort relogio;

    public JpaProvedorRepository(ProvedorJpaRepository jpa, UsuarioAtualPort usuario, RelogioPort relogio) {
        this.jpa = jpa;
        this.usuario = usuario;
        this.relogio = relogio;
    }

    @Override
    public ProvedorIA salvar(ProvedorIA provedor) {
        long dono = usuario.id();
        if (provedor.id() != null && !jpa.existsByIdAndUsuarioId(provedor.id(), dono))
            throw new RecursoNaoEncontradoException("Provedor " + provedor.id() + " nao encontrado");
        long id = jpa.save(ProvedorEntity.de(provedor, dono)).paraDominio().id();
        return buscarPorId(id).orElseThrow();
    }

    @Override
    public Optional<ProvedorIA> buscarPorId(long id) {
        return jpa.findByIdAndUsuarioId(id, usuario.id()).map(ProvedorEntity::paraDominio);
    }

    @Override
    public List<ProvedorIA> listar() {
        return jpa.findByUsuarioIdOrderByNomeAsc(usuario.id()).stream().map(ProvedorEntity::paraDominio).toList();
    }

    @Override
    public boolean existeNome(String nome, Long ignorarId) {
        return jpa.existeNome(usuario.id(), nome, ignorarId);
    }

    @Override
    public boolean remover(long id) {
        return jpa.apagar(id, usuario.id()) > 0;
    }

    @Override
    public void gravarChave(long id, byte[] cifrada, String chaveFinal) {
        jpa.gravarChave(id, usuario.id(), cifrada, chaveFinal);
    }

    @Override
    public Optional<byte[]> chaveCifrada(long id) {
        return jpa.chaveCifrada(id, usuario.id());
    }

    @Override
    public List<byte[]> todasAsChavesCifradas() {
        return jpa.todasAsChaves(usuario.id());
    }

    @Override
    public void registrarTeste(long id, boolean ok, Instant quando) {
        jpa.registrarTeste(id, usuario.id(), ok, quando);
    }

    @Override
    public Optional<Long> ativo() {
        return jpa.ativo(usuario.id());
    }

    @Override
    public void definirAtivo(Long provedorId, Instant quando) {
        jpa.definirAtivo(usuario.id(), provedorId, quando);
    }

    @Override
    public int chamadas(long provedorId, LocalDate dia) {
        return jpa.chamadas(usuario.id(), provedorId, dia);
    }

    @Override
    public void registrarChamada(long provedorId, LocalDate dia) {
        jpa.registrarChamada(usuario.id(), provedorId, dia);
    }

    @Override
    public void registrarMascaramento(String tipo, int quantidade) {
        jpa.registrarMascaramento(usuario.id(), tipo, quantidade, relogio.agora());
    }
}
