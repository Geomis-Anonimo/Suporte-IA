package dev.api.agente.presentation.controller;

import dev.api.agente.core.application.WhatsappService;
import dev.api.agente.core.application.WhatsappService.DadosMonitorado;
import dev.api.agente.core.application.WhatsappService.Situacao;
import dev.api.agente.core.application.port.WhatsappGateway.Grupo;
import dev.api.agente.core.domain.Monitorado;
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

/** WhatsApp do usuario (tela Canais da PWA). */
@RestController
@RequestMapping("/api/agente/whatsapp")
public class WhatsappController {

    /** {@code qrcode} (data URL) so vem enquanto falta ler o QR; nulo se ja conectou. */
    public record ConexaoResponse(String qrcode) { }

    public record GrupoGeomisRequest(String jid, String nome) { }

    public record PalavrasRequest(String palavras) { }

    private final WhatsappService whatsapp;

    public WhatsappController(WhatsappService whatsapp) {
        this.whatsapp = whatsapp;
    }

    @GetMapping
    public Situacao situacao() {
        return whatsapp.situacao();
    }

    @PostMapping("/conectar")
    public ConexaoResponse conectar() {
        return new ConexaoResponse(whatsapp.conectar().orElse(null));
    }

    @PostMapping("/desconectar")
    public ResponseEntity<Void> desconectar() {
        whatsapp.desconectar();
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/grupos")
    public List<Grupo> grupos() {
        return whatsapp.grupos();
    }

    @PutMapping("/grupo-geomis")
    public ResponseEntity<Void> grupoGeomis(@RequestBody GrupoGeomisRequest r) {
        whatsapp.definirGrupoGeomis(r.jid(), r.nome());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/palavras-chave")
    public ResponseEntity<Void> palavras(@RequestBody PalavrasRequest r) {
        whatsapp.definirPalavrasChave(r.palavras());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/monitorados")
    public List<Monitorado> monitorados() {
        return whatsapp.monitorados();
    }

    @PostMapping("/monitorados")
    public ResponseEntity<Monitorado> monitorar(@RequestBody DadosMonitorado d) {
        Monitorado m = whatsapp.monitorar(d);
        return ResponseEntity.created(URI.create("/api/agente/whatsapp/monitorados/" + m.id())).body(m);
    }

    /** Campos nulos ficam como estao; {@code ativo: false} para de monitorar sem apagar. */
    @PutMapping("/monitorados/{id}")
    public Monitorado alterar(@PathVariable long id, @RequestBody DadosMonitorado d) {
        return whatsapp.alterar(id, d);
    }

    @DeleteMapping("/monitorados/{id}")
    public ResponseEntity<Void> remover(@PathVariable long id) {
        whatsapp.remover(id);
        return ResponseEntity.noContent().build();
    }
}
