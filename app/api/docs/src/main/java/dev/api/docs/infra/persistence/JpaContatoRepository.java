package dev.api.docs.infra.persistence;

import dev.api.docs.core.application.port.ContatoRepository;
import dev.api.docs.core.domain.Contato;
import java.util.List;
import java.util.Optional;

/** Adaptador JPA (PostgreSQL) da porta {@link ContatoRepository}. */
public class JpaContatoRepository implements ContatoRepository {
    private final ContatoJpaRepository jpa;

    public JpaContatoRepository(ContatoJpaRepository jpa) { this.jpa = jpa; }

    @Override
    public Contato salvar(Contato contato) {
        return jpa.save(ContatoEntity.de(contato)).paraDominio();
    }

    @Override
    public Optional<Contato> buscarPorId(long id) {
        return jpa.findById(id).map(ContatoEntity::paraDominio);
    }

    @Override
    public List<Contato> listar(String grupo) {
        List<ContatoEntity> lista = grupo == null ? jpa.findAllByOrderByGrupoAscNomeAsc() : jpa.findByGrupoOrderByNomeAsc(grupo);
        return lista.stream().map(ContatoEntity::paraDominio).toList();
    }

    @Override
    public boolean existeEmail(String grupo, String email, Long ignorarId) {
        return jpa.existeEmail(grupo, email, ignorarId);
    }

    @Override
    public boolean remover(long id) {
        return jpa.apagar(id) > 0;
    }
}
