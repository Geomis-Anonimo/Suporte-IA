package dev.api.docs.presentation.controller;

import dev.api.docs.core.application.AnexoService;
import dev.api.docs.core.domain.Anexo;
import dev.api.docs.presentation.dto.DocsDtos.AnexoResponse;
import dev.api.shared.core.DadosInvalidosException;
import dev.api.shared.core.port.RelogioPort;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Anexos das notas. O download e sempre "baixar arquivo", nunca aberto dentro do app: um HTML recebido de
 * terceiros nao roda (Content-Disposition attachment + nosniff + CSP sandbox).
 */
@RestController
public class AnexoController {
    private final AnexoService anexos;
    private final RelogioPort relogio;

    public AnexoController(AnexoService anexos, RelogioPort relogio) {
        this.anexos = anexos;
        this.relogio = relogio;
    }

    @GetMapping("/api/docs/{documentoId}/anexos")
    public List<AnexoResponse> listar(@PathVariable long documentoId) {
        return anexos.listar(documentoId).stream().map(a -> AnexoResponse.de(a, relogio.fuso())).toList();
    }

    /** multipart/form-data com o campo {@code arquivo}. Ate 15 MB; pdf, png, jpg, html, txt ou json. */
    @PostMapping(value = "/api/docs/{documentoId}/anexos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AnexoResponse> anexar(@PathVariable long documentoId, @RequestParam("arquivo") MultipartFile arquivo)
            throws IOException {
        if (arquivo.getOriginalFilename() == null) throw new DadosInvalidosException("arquivo sem nome");
        Anexo anexo = anexos.anexar(documentoId, arquivo.getOriginalFilename(), arquivo.getBytes());
        return ResponseEntity.created(URI.create("/api/anexos/" + anexo.id())).body(AnexoResponse.de(anexo, relogio.fuso()));
    }

    @GetMapping("/api/anexos/{id}")
    public ResponseEntity<byte[]> baixar(@PathVariable long id) {
        AnexoService.Arquivo arquivo = anexos.baixar(id);
        Anexo a = arquivo.anexo();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(a.tipoConteudo()))
                .contentLength(a.tamanho())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(a.nome(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "sandbox")
                .body(arquivo.dados());
    }

    @DeleteMapping("/api/anexos/{id}")
    public ResponseEntity<Void> remover(@PathVariable long id) {
        anexos.remover(id);
        return ResponseEntity.noContent().build();
    }
}
