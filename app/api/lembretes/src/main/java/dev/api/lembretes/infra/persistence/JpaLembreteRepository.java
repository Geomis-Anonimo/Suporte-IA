package dev.api.lembretes.infra.persistence;

import dev.api.lembretes.core.application.LembreteNaoEncontradoException;
import dev.api.lembretes.core.application.port.LembreteRepository;
import dev.api.lembretes.core.application.port.LembreteRepository.Vencido;
import dev.api.lembretes.core.domain.Lembrete;
import dev.api.shared.core.port.UsuarioAtualPort;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Adaptador JPA (PostgreSQL) da porta {@link LembreteRepository}. Tudo restrito ao usuario da sessao, menos os dois
 * metodos do agendador (processo do sistema).
 */
public class JpaLembreteRepository implements LembreteRepository {
    private final LembreteJpaRepository jpa;
    private final UsuarioAtualPort usuario;

    public JpaLembreteRepository(LembreteJpaRepository jpa, UsuarioAtualPort usuario) {
        this.jpa = jpa;
        this.usuario = usuario;
    }

    @Override
    public Lembrete salvar(Lembrete lembrete) {
        long dono = usuario.id();
        if (lembrete.id() != null && !jpa.existsByIdAndUsuarioId(lembrete.id(), dono))
            throw new LembreteNaoEncontradoException(lembrete.id());
        return jpa.save(LembreteEntity.de(lembrete, dono)).paraDominio();
    }

    @Override
    public Optional<Lembrete> buscarPorId(long id) {
        return jpa.findByIdAndUsuarioId(id, usuario.id()).map(LembreteEntity::paraDominio);
    }

    @Override
    public List<Lembrete> listar(Boolean ativo) {
        long dono = usuario.id();
        List<LembreteEntity> lista = ativo == null
                ? jpa.findByUsuarioIdOrderByProximaOcorrenciaAscIdAsc(dono)
                : jpa.findByUsuarioIdAndAtivoOrderByProximaOcorrenciaAscIdAsc(dono, ativo);
        return lista.stream().map(LembreteEntity::paraDominio).toList();
    }

    @Override
    public List<Vencido> buscarComDisparoAte(Instant limite) {
        return jpa.buscarComDisparoAte(limite).stream().map(e -> new Vencido(e.usuarioId(), e.paraDominio())).toList();
    }

    @Override
    public void atualizarAgenda(Lembrete l) {
        jpa.atualizarAgenda(l.id(), l.proximaOcorrencia(), l.proximoDisparo(), l.ativo());
    }

    @Override
    public boolean remover(long id) {
        return jpa.apagar(id, usuario.id()) > 0;
    }
}
