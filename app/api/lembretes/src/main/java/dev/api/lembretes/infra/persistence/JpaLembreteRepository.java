package dev.api.lembretes.infra.persistence;

import dev.api.lembretes.core.application.port.LembreteRepository;
import dev.api.lembretes.core.domain.Lembrete;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Adaptador JPA (PostgreSQL) da porta {@link LembreteRepository}. */
public class JpaLembreteRepository implements LembreteRepository {
    private final LembreteJpaRepository jpa;

    public JpaLembreteRepository(LembreteJpaRepository jpa) { this.jpa = jpa; }

    @Override
    public Lembrete salvar(Lembrete lembrete) {
        return jpa.save(LembreteEntity.de(lembrete)).paraDominio();
    }

    @Override
    public Optional<Lembrete> buscarPorId(long id) {
        return jpa.findById(id).map(LembreteEntity::paraDominio);
    }

    @Override
    public List<Lembrete> listar(Boolean ativo) {
        List<LembreteEntity> lista = ativo == null
                ? jpa.findAllByOrderByProximaOcorrenciaAscIdAsc()
                : jpa.findByAtivoOrderByProximaOcorrenciaAscIdAsc(ativo);
        return lista.stream().map(LembreteEntity::paraDominio).toList();
    }

    @Override
    public List<Lembrete> buscarComDisparoAte(Instant limite) {
        return jpa.buscarComDisparoAte(limite).stream().map(LembreteEntity::paraDominio).toList();
    }

    @Override
    public boolean remover(long id) {
        return jpa.apagar(id) > 0;
    }
}
