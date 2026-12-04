package dev.api.docs.presentation.controller;

import dev.api.docs.core.application.DocumentoService;
import dev.api.docs.core.application.DocumentoService.EdicaoNota;
import dev.api.docs.core.application.DocumentoService.FiltroNotas;
import dev.api.docs.core.application.DocumentoService.NovaNota;
import dev.api.docs.core.domain.Documento;
import dev.api.docs.core.domain.TipoDocumento;
import dev.api.docs.infra.exportacao.ExportadorZip;
import dev.api.docs.presentation.dto.DocsDtos;
import dev.api.docs.presentation.dto.DocsDtos.ArvoreSquadResponse;
import dev.api.docs.presentation.dto.DocsDtos.EdicaoRequest;
import dev.api.docs.presentation.dto.DocsDtos.NotaRequest;
import dev.api.docs.presentation.dto.DocsDtos.NotaResponse;
import dev.api.docs.presentation.dto.DocsDtos.RestaurarVersaoRequest;
import dev.api.docs.presentation.dto.DocsDtos.ResumoResponse;
import dev.api.docs.presentation.dto.DocsDtos.VersaoResponse;
import dev.api.shared.core.port.RelogioPort;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/** Notas de projeto (antiga pasta docs/): busca, leitura, edicao com historico, lixeira e exportacao. */
@RestController
@RequestMapping("/api/docs")
public class DocumentoController {
    private final DocumentoService notas;
    private final ExportadorZip exportador;
    private final RelogioPort relogio;

    public DocumentoController(DocumentoService notas, ExportadorZip exportador, RelogioPort relogio) {
        this.notas = notas;
        this.exportador = exportador;
        this.relogio = relogio;
    }

    /** Lista ou busca (com {@code busca}: por relevancia, com trecho). Sem o conteudo. Padrao 20, maximo 100. */
    @GetMapping
    public List<ResumoResponse> buscar(@RequestParam(required = false) String busca,
                                       @RequestParam(required = false) String squad,
                                       @RequestParam(required = false) String projeto,
                                       @RequestParam(required = false) TipoDocumento tipo,
                                       @RequestParam(required = false) String tag,
                                       @RequestParam(required = false) Integer limite,
                                       @RequestParam(required = false) Integer pagina) {
        var filtro = new FiltroNotas(busca, squad, projeto, tipo, tag, limite, pagina);
        return DocsDtos.resumos(notas.buscar(filtro), relogio.fuso());
    }

    /** Todas as notas por time e projeto (substitui o antigo INDEX.md). */
    @GetMapping("/arvore")
    public List<ArvoreSquadResponse> arvore() {
        return notas.arvore().stream().map(s -> ArvoreSquadResponse.de(s, relogio.fuso())).toList();
    }

    @GetMapping("/lixeira")
    public List<ResumoResponse> lixeira() {
        return DocsDtos.resumos(notas.lixeira(), relogio.fuso());
    }

    /** Segue os links de tarefas e lembretes (ex.: guardian/projects/x/README.md). */
    @GetMapping("/por-caminho")
    public NotaResponse porCaminho(@RequestParam String caminho) {
        return resposta(notas.obterPorCaminho(caminho));
    }

    @GetMapping("/{id}")
    public NotaResponse obter(@PathVariable long id) {
        return resposta(notas.obter(id));
    }

    @PostMapping
    public ResponseEntity<NotaResponse> criar(@Valid @RequestBody NotaRequest r) {
        Documento nova = notas.criar(new NovaNota(r.caminho(), r.conteudoMd(), r.tags()));
        return ResponseEntity.created(URI.create("/api/docs/" + nova.id())).body(resposta(nova));
    }

    @PutMapping("/{id}")
    public NotaResponse atualizar(@PathVariable long id, @Valid @RequestBody EdicaoRequest r) {
        return resposta(notas.atualizar(id, new EdicaoNota(r.caminho(), r.conteudoMd(), r.tags(), r.versao())));
    }

    /** Vai para a lixeira (exclusao logica). */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable long id) {
        notas.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/restaurar")
    public NotaResponse restaurar(@PathVariable long id) {
        return resposta(notas.restaurar(id));
    }

    @GetMapping("/{id}/versoes")
    public List<VersaoResponse> versoes(@PathVariable long id) {
        return notas.versoes(id).stream().map(v -> VersaoResponse.resumo(v, relogio.fuso())).toList();
    }

    @GetMapping("/{id}/versoes/{versao}")
    public VersaoResponse versao(@PathVariable long id, @PathVariable int versao) {
        return VersaoResponse.completa(notas.versao(id, versao), relogio.fuso());
    }

    /** Cria uma versao nova com o conteudo da antiga. O corpo traz a versao atual que voce leu. */
    @PostMapping("/{id}/versoes/{versao}/restaurar")
    public NotaResponse restaurarVersao(@PathVariable long id, @PathVariable int versao,
                                        @Valid @RequestBody RestaurarVersaoRequest r) {
        return resposta(notas.restaurarVersao(id, versao, r.versao()));
    }

    /** .zip com a estrutura da antiga pasta docs/ (notas, anexos e contatos.json). */
    @GetMapping("/exportar")
    public ResponseEntity<StreamingResponseBody> exportar() {
        String nome = "notas-" + LocalDate.now(relogio.fuso()) + ".zip";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/zip"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(nome).build().toString())
                .body(exportador::exportar);
    }

    private NotaResponse resposta(Documento d) {
        return NotaResponse.de(d, relogio.fuso());
    }
}
