package dev.api.acesso.infra.persistence;

import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.Papel;
import dev.api.acesso.core.domain.Usuario;
import java.util.List;
import java.util.Optional;
import org.springframework.transaction.annotation.Transactional;

/** Adaptador JPA da porta {@link UsuarioRepository}. */
public class JpaUsuarioRepository implements UsuarioRepository {
    private final UsuarioJpaRepository jpa;

    public JpaUsuarioRepository(UsuarioJpaRepository jpa) { this.jpa = jpa; }

    @Override
    public Usuario salvar(Usuario usuario) { return jpa.save(UsuarioEntity.de(usuario)).paraDominio(); }

    @Override
    @Transactional
    public Usuario inserirComId(long id, Usuario u) {
        jpa.inserirComId(id, u.nome(), u.email(), u.papel().name(), u.criadoEm());
        jpa.acertarSequencia();
        return jpa.findById(id).orElseThrow().paraDominio();
    }

    @Override
    public Optional<Usuario> buscarPorId(long id) { return jpa.findById(id).map(UsuarioEntity::paraDominio); }

    @Override
    public Optional<Usuario> buscarPorEmail(String email) { return jpa.buscarPorEmail(email).map(UsuarioEntity::paraDominio); }

    @Override
    public List<Usuario> listar() { return jpa.findAllByOrderByNomeAsc().stream().map(UsuarioEntity::paraDominio).toList(); }

    @Override
    public long contarAdminsAtivos() { return jpa.contarAtivos(Papel.ADMIN); }

    @Override
    public boolean existeAlgum() { return jpa.count() > 0; }
}
