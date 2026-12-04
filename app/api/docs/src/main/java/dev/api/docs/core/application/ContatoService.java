package dev.api.docs.core.application;

import dev.api.docs.core.application.port.ContatoRepository;
import dev.api.docs.core.domain.Contato;
import dev.api.shared.core.ConflitoException;
import dev.api.shared.core.RecursoNaoEncontradoException;
import java.util.List;
import java.util.Locale;

/** Contatos dos times (antigo docs/contatos.json). E-mail e unico dentro do grupo. */
public class ContatoService {

    public record ContatoDados(String grupo, String nome, String email, String obs) { }

    private final ContatoRepository repo;

    public ContatoService(ContatoRepository repo) {
        this.repo = repo;
    }

    public List<Contato> listar(String grupo) {
        return repo.listar(grupo == null || grupo.isBlank() ? null : grupo.strip().toLowerCase(Locale.ROOT));
    }

    public Contato criar(ContatoDados d) {
        Contato novo = new Contato(null, d.grupo(), d.nome(), d.email(), d.obs());
        recusarRepetido(novo, null);
        return repo.salvar(novo);
    }

    public Contato atualizar(long id, ContatoDados d) {
        obter(id);
        Contato editado = new Contato(id, d.grupo(), d.nome(), d.email(), d.obs());
        recusarRepetido(editado, id);
        return repo.salvar(editado);
    }

    public Contato obter(long id) {
        return repo.buscarPorId(id).orElseThrow(() -> new RecursoNaoEncontradoException("Contato " + id + " nao encontrado"));
    }

    public void remover(long id) {
        if (!repo.remover(id)) throw new RecursoNaoEncontradoException("Contato " + id + " nao encontrado");
    }

    private void recusarRepetido(Contato c, Long ignorarId) {
        if (repo.existeEmail(c.grupo(), c.email(), ignorarId))
            throw new ConflitoException("O grupo " + c.grupo() + " ja tem o contato " + c.email());
    }
}
