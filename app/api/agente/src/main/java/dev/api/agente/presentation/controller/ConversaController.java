package dev.api.agente.presentation.controller;

import dev.api.agente.core.application.ConversaService;
import dev.api.agente.core.application.ConversaService.Acao;
import dev.api.agente.core.domain.Conversa;
import dev.api.agente.core.domain.MensagemGravada;
import dev.api.shared.core.port.RelogioPort;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.net.URI;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Conversa com o Geomis (tela Conversa da PWA). As ferramentas usam a mesma credencial desta requisicao. */
@RestController
@RequestMapping("/api/agente/conversas")
public class ConversaController {

    public record NovaConversaRequest(String canal) { }

    public record EnviarRequest(@NotBlank String texto) { }

    public record ConversaResponse(long id, String canal, String titulo, ZonedDateTime criadaEm, ZonedDateTime atualizadaEm) {
        static ConversaResponse de(Conversa c, ZoneId fuso) {
            return new ConversaResponse(c.id(), c.canal(), c.titulo(), c.criadaEm().atZone(fuso), c.atualizadaEm().atZone(fuso));
        }
    }

    /** {@code ferramentas}: nomes pedidos pelo assistente; {@code ferramenta}: em resultados, qual ferramenta respondeu. */
    public record MensagemResponse(long id, String papel, String texto, List<String> ferramentas, String ferramenta,
                                   ZonedDateTime criadaEm) {
        static MensagemResponse de(MensagemGravada m, ZoneId fuso) {
            var msg = m.mensagem();
            return new MensagemResponse(m.id(), msg.papel().name(), msg.texto(),
                    msg.chamadas().stream().map(c -> c.nome()).toList(), msg.nomeFerramenta(), m.criadaEm().atZone(fuso));
        }
    }

    /** Resposta do agente, as ferramentas usadas no caminho e quantos segredos o proxy mascarou ("🛡 N"). */
    public record RespostaResponse(MensagemResponse mensagem, List<Acao> acoes, int segredosMascarados) { }

    private final ConversaService conversas;
    private final RelogioPort relogio;

    public ConversaController(ConversaService conversas, RelogioPort relogio) {
        this.conversas = conversas;
        this.relogio = relogio;
    }

    @PostMapping
    public ResponseEntity<ConversaResponse> criar(@RequestBody(required = false) NovaConversaRequest r) {
        Conversa c = conversas.criar(r == null ? null : r.canal());
        return ResponseEntity.created(URI.create("/api/agente/conversas/" + c.id())).body(ConversaResponse.de(c, relogio.fuso()));
    }

    @GetMapping
    public List<ConversaResponse> listar() {
        return conversas.listar().stream().map(c -> ConversaResponse.de(c, relogio.fuso())).toList();
    }

    /** Em ordem cronologica; para carregar as mais antigas, passe {@code antesDe} = id da mais antiga ja carregada. */
    @GetMapping("/{id}/mensagens")
    public List<MensagemResponse> mensagens(@PathVariable long id, @RequestParam(required = false) Long antesDe,
                                            @RequestParam(required = false) Integer limite) {
        return conversas.mensagens(id, antesDe, limite).stream().map(m -> MensagemResponse.de(m, relogio.fuso())).toList();
    }

    @PostMapping("/{id}/mensagens")
    public RespostaResponse enviar(@PathVariable long id, @Valid @RequestBody EnviarRequest r,
                                   @RequestHeader("Authorization") String credencial) {
        var resultado = conversas.enviar(id, r.texto(), credencial);
        return new RespostaResponse(MensagemResponse.de(resultado.resposta(), relogio.fuso()), resultado.acoes(),
                resultado.segredosMascarados());
    }
}
