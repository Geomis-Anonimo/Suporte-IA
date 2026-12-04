package dev.api.docs.presentation.controller;

import dev.api.docs.core.application.ContatoService;
import dev.api.docs.core.application.ContatoService.ContatoDados;
import dev.api.docs.core.domain.Contato;
import dev.api.docs.presentation.dto.DocsDtos.ContatoRequest;
import dev.api.docs.presentation.dto.DocsDtos.ContatoResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Contatos dos times (antigo docs/contatos.json), para convites de reuniao. */
@RestController
@RequestMapping("/api/contatos")
public class ContatoController {
    private final ContatoService contatos;

    public ContatoController(ContatoService contatos) {
        this.contatos = contatos;
    }

    @GetMapping
    public List<ContatoResponse> listar(@RequestParam(required = false) String grupo) {
        return contatos.listar(grupo).stream().map(ContatoResponse::de).toList();
    }

    @PostMapping
    public ResponseEntity<ContatoResponse> criar(@Valid @RequestBody ContatoRequest r) {
        Contato c = contatos.criar(new ContatoDados(r.grupo(), r.nome(), r.email(), r.obs()));
        return ResponseEntity.created(URI.create("/api/contatos/" + c.id())).body(ContatoResponse.de(c));
    }

    @PutMapping("/{id}")
    public ContatoResponse atualizar(@PathVariable long id, @Valid @RequestBody ContatoRequest r) {
        return ContatoResponse.de(contatos.atualizar(id, new ContatoDados(r.grupo(), r.nome(), r.email(), r.obs())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@PathVariable long id) {
        contatos.remover(id);
        return ResponseEntity.noContent().build();
    }
}
