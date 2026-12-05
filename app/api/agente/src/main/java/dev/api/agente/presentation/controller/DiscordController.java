package dev.api.agente.presentation.controller;

import dev.api.agente.core.application.DiscordService;
import dev.api.agente.core.application.DiscordService.Estado;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.RelogioPort;
import java.time.ZonedDateTime;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Vinculo da conta com o Discord (tela Perfil da PWA). */
@RestController
@RequestMapping("/api/agente/discord")
public class DiscordController {

    /** O codigo vale 10 minutos e so aparece nesta resposta. */
    public record CodigoResponse(String codigo, ZonedDateTime expiraEm, String instrucao) { }

    private final DiscordService discord;
    private final RelogioPort relogio;

    public DiscordController(DiscordService discord, RelogioPort relogio) {
        this.discord = discord;
        this.relogio = relogio;
    }

    @GetMapping
    public Estado estado() {
        return discord.estado();
    }

    @PostMapping("/codigo")
    public CodigoResponse gerarCodigo() {
        var c = discord.gerarCodigo();
        return new CodigoResponse(c.codigo(), c.expiraEm().atZone(relogio.fuso()),
                "Mande por mensagem direta ao bot: vincular " + c.codigo());
    }

    @DeleteMapping
    public ResponseEntity<Void> desvincular() {
        if (!discord.desvincular()) throw new RecursoNaoEncontradoException("Nenhum Discord vinculado");
        return ResponseEntity.noContent().build();
    }
}
