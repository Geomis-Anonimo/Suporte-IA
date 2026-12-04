package dev.api.acesso.core.application.port;

import dev.api.acesso.core.domain.Usuario;
import java.util.List;
import java.util.Optional;

public interface UsuarioRepository {
    /** Insere (id nulo) ou atualiza. */
    Usuario salvar(Usuario usuario);

    /** Insere com id fixo (so o ADMIN inicial, id 1: os dados que ja existiam pertencem a ele). */
    Usuario inserirComId(long id, Usuario usuario);

    Optional<Usuario> buscarPorId(long id);

    /** E-mail ja normalizado (minusculas). */
    Optional<Usuario> buscarPorEmail(String email);

    /** Todos, inclusive inativos e excluidos, por nome. */
    List<Usuario> listar();

    long contarAdminsAtivos();

    boolean existeAlgum();
}
