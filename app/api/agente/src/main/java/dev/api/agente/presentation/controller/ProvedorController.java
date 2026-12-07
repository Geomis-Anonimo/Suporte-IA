package dev.api.agente.presentation.controller;

import dev.api.agente.core.application.ProvedorService;
import dev.api.agente.core.application.ProvedorService.DadosProvedor;
import dev.api.agente.core.domain.ProvedorIA;
import dev.api.agente.presentation.dto.AgenteDtos.ChaveRequest;
import dev.api.agente.presentation.dto.AgenteDtos.ModeloResponse;
import dev.api.agente.presentation.dto.AgenteDtos.ProvedorRequest;
import dev.api.agente.presentation.dto.AgenteDtos.ProvedorResponse;
import dev.api.agente.presentation.dto.AgenteDtos.TesteResponse;
import dev.api.shared.core.port.RelogioPort;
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
import org.springframework.web.bind.annotation.RestController;

/** Provedores de IA do usuario (tela Conexao da PWA). */
@RestController
@RequestMapping("/api/agente/provedores")
public class ProvedorController {
    private final ProvedorService provedores;
    private final RelogioPort relogio;

    public ProvedorController(ProvedorService provedores, RelogioPort relogio) {
        this.provedores = provedores;
        this.relogio = relogio;
    }

    @GetMapping
    public List<ProvedorResponse> listar() {
        Long ativo = provedores.ativo().orElse(null);
        return provedores.listar().stream().map(p -> ProvedorResponse.de(p, ativo, relogio.fuso())).toList();
    }

    @GetMapping("/{id}")
    public ProvedorResponse obter(@PathVariable long id) {
        return resposta(provedores.obter(id));
    }

    @PostMapping
    public ResponseEntity<ProvedorResponse> criar(@Valid @RequestBody ProvedorRequest r) {
        ProvedorIA p = provedores.criar(dados(r));
        return ResponseEntity.created(URI.create("/api/agente/provedores/" + p.id())).body(resposta(p));
    }

    /** Mudar o urlBase apaga a chave salva. */
    @PutMapping("/{id}")
    public ProvedorResponse atualizar(@PathVariable long id, @Valid @RequestBody ProvedorRequest r) {
        return resposta(provedores.atualizar(id, dados(r)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@PathVariable long id) {
        provedores.remover(id);
        return ResponseEntity.noContent().build();
    }

    /** Guarda a chave cifrada. A resposta mostra so os 4 ultimos caracteres. */
    @PutMapping("/{id}/chave")
    public ProvedorResponse definirChave(@PathVariable long id, @Valid @RequestBody ChaveRequest r) {
        return resposta(provedores.definirChave(id, r.chave()));
    }

    @DeleteMapping("/{id}/chave")
    public ProvedorResponse removerChave(@PathVariable long id) {
        return resposta(provedores.removerChave(id));
    }

    @PostMapping("/{id}/ativar")
    public ProvedorResponse ativar(@PathVariable long id) {
        provedores.ativar(id);
        return resposta(provedores.obter(id));
    }

    @PostMapping("/{id}/testar")
    public TesteResponse testar(@PathVariable long id) {
        return TesteResponse.de(provedores.testar(id));
    }

    /** Provedores nativos: modelos de conversa (no OpenRouter, so os que aceitam ferramentas, com preco). */
    @GetMapping("/{id}/modelos")
    public List<ModeloResponse> modelos(@PathVariable long id) {
        return provedores.modelos(id).stream().map(ModeloResponse::de).toList();
    }

    private ProvedorResponse resposta(ProvedorIA p) {
        return ProvedorResponse.de(p, provedores.ativo().orElse(null), relogio.fuso());
    }

    private static DadosProvedor dados(ProvedorRequest r) {
        return new DadosProvedor(r.tipo(), r.nome(), r.urlBase(), r.modelo(), r.limiteChamadasDia());
    }
}
