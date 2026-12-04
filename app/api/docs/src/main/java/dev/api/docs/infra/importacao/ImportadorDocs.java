package dev.api.docs.infra.importacao;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.api.docs.core.application.AnexoService;
import dev.api.docs.core.application.ContatoService;
import dev.api.docs.core.application.ContatoService.ContatoDados;
import dev.api.docs.core.application.DocumentoService;
import dev.api.docs.core.application.DocumentoService.NovaNota;
import dev.api.docs.core.domain.Anexo;
import dev.api.docs.core.domain.Documento;
import dev.api.docs.core.domain.ResumoDocumento;
import dev.api.shared.core.ConflitoException;
import dev.api.shared.core.DadosInvalidosException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Importacao unica da antiga pasta docs/ para o banco: notas (.md), anexos (arquivos em pastas anexos/) e
 * contatos.json. Idempotente: nota ou contato que ja existe e pulado, entao pode rodar de novo sem duplicar.
 * Le a pasta somente leitura e nunca apaga nada. Passa pelas mesmas validacoes das rotas (caminho, tamanho,
 * tipo de anexo, segredos): o que nao passa vai para "recusados", com o motivo.
 */
public class ImportadorDocs {

    /** O que aconteceu com cada arquivo (so caminhos e motivos, nunca conteudo). */
    public record Relatorio(int notas, int anexos, int contatos, List<String> pulados, List<String> recusados) { }

    /** Arquivos da raiz que viram rota e nao sao importados. */
    private static final String INDICE = "INDEX.md";
    private static final String CONTATOS = "contatos.json";

    private final DocumentoService documentos;
    private final AnexoService anexos;
    private final ContatoService contatos;
    private final ObjectMapper json;

    public ImportadorDocs(DocumentoService documentos, AnexoService anexos, ContatoService contatos, ObjectMapper json) {
        this.documentos = documentos;
        this.anexos = anexos;
        this.contatos = contatos;
        this.json = json;
    }

    public Relatorio importar(Path raiz) throws IOException {
        if (!Files.isDirectory(raiz)) throw new IllegalArgumentException("Pasta de importacao nao encontrada: " + raiz);
        List<Path> arquivos = listarArquivos(raiz);
        List<String> pulados = new ArrayList<>();
        List<String> recusados = new ArrayList<>();
        int notas = 0;
        int anexosImportados = 0;
        int contatosImportados = 0;

        // 1. notas primeiro (os anexos precisam delas)
        for (Path arquivo : arquivos) {
            String rel = relativo(raiz, arquivo);
            if (!rel.endsWith(".md") || dentroDeAnexos(rel)) continue;
            if (rel.equals(INDICE)) {
                pulados.add(rel + ": o indice agora e a rota GET /api/docs/arvore");
                continue;
            }
            try {
                if (documentos.existe(rel)) {
                    pulados.add(rel + ": ja existe");
                    continue;
                }
                documentos.criar(new NovaNota(rel, lerTexto(arquivo), null), dataDoArquivo(arquivo));
                notas++;
            } catch (IllegalArgumentException | DadosInvalidosException | ConflitoException e) {
                recusados.add(rel + ": " + e.getMessage());
            }
        }

        // 2. anexos (arquivos dentro de uma pasta anexos/)
        List<ResumoDocumento> ativas = documentos.ativas();
        for (Path arquivo : arquivos) {
            String rel = relativo(raiz, arquivo);
            if (!dentroDeAnexos(rel)) continue;
            Optional<ResumoDocumento> alvo = notaParaAnexo(rel, ativas);
            if (alvo.isEmpty()) {
                recusados.add(rel + ": nenhuma nota para anexar (nem nota com a mesma data nem README do projeto)");
                continue;
            }
            String nome = arquivo.getFileName().toString();
            try {
                boolean jaTem = anexos.listar(alvo.get().id()).stream().map(Anexo::nome).anyMatch(nome::equals);
                if (jaTem) {
                    pulados.add(rel + ": ja anexado a " + alvo.get().caminho());
                    continue;
                }
                long tamanho = Files.size(arquivo);
                if (tamanho > Anexo.MAX_BYTES) throw new DadosInvalidosException("arquivo passa de 15 MB");
                anexos.anexar(alvo.get().id(), nome, Files.readAllBytes(arquivo), dataDoArquivo(arquivo));
                anexosImportados++;
            } catch (IllegalArgumentException | DadosInvalidosException | ConflitoException e) {
                recusados.add(rel + ": " + e.getMessage());
            }
        }

        // 3. contatos.json da raiz; 4. qualquer outro arquivo e recusado (tipo nao suportado)
        for (Path arquivo : arquivos) {
            String rel = relativo(raiz, arquivo);
            if (rel.endsWith(".md") || dentroDeAnexos(rel)) continue;
            if (!rel.equals(CONTATOS)) {
                recusados.add(rel + ": tipo de arquivo nao suportado fora de uma pasta anexos/");
                continue;
            }
            for (ContatoDados c : lerContatos(arquivo)) {
                try {
                    contatos.criar(c);
                    contatosImportados++;
                } catch (ConflitoException e) {
                    pulados.add(CONTATOS + ": " + c.grupo() + " ja tem esse contato");
                } catch (IllegalArgumentException e) {
                    recusados.add(CONTATOS + " (" + c.grupo() + "): " + e.getMessage());
                }
            }
        }
        return new Relatorio(notas, anexosImportados, contatosImportados, pulados, recusados);
    }

    /**
     * Nota que recebe um anexo de {@code <pasta>/anexos/<nome>}: se o nome comeca com uma data, a nota da mesma
     * pasta com o mesmo prefixo de data; senao (ou se nao houver), o README.md da pasta.
     */
    static Optional<ResumoDocumento> notaParaAnexo(String rel, List<ResumoDocumento> ativas) {
        int posAnexos = rel.lastIndexOf("/anexos/");
        String pasta = posAnexos < 0 ? "" : rel.substring(0, posAnexos);
        String nome = rel.substring(rel.lastIndexOf('/') + 1);
        String prefixo = pasta.isEmpty() ? "" : pasta + "/";
        if (nome.matches("^\\d{4}-\\d{2}-\\d{2}.*")) {
            String data = nome.substring(0, 10);
            Optional<ResumoDocumento> mesmaData = ativas.stream()
                    .filter(r -> r.caminho().startsWith(prefixo))
                    .filter(r -> r.caminho().substring(r.caminho().lastIndexOf('/') + 1).startsWith(data))
                    .min(Comparator.comparing(ResumoDocumento::caminho));
            if (mesmaData.isPresent()) return mesmaData;
        }
        return ativas.stream().filter(r -> r.caminho().equals(prefixo + "README.md")).findFirst();
    }

    private List<ContatoDados> lerContatos(Path arquivo) throws IOException {
        JsonNode raiz = json.readTree(arquivo.toFile());
        List<ContatoDados> lista = new ArrayList<>();
        for (Map.Entry<String, JsonNode> grupo : raiz.properties()) {
            if (grupo.getKey().startsWith("_") || !grupo.getValue().isArray()) continue; // ex.: "_aviso"
            List<Map<String, String>> itens = json.convertValue(grupo.getValue(), new TypeReference<>() { });
            for (Map<String, String> c : itens)
                lista.add(new ContatoDados(grupo.getKey(), c.get("nome"), c.get("email"), c.get("obs")));
        }
        return lista;
    }

    /** Arquivos comuns (sem seguir links), em ordem de caminho para o resultado ser previsivel. */
    private static List<Path> listarArquivos(Path raiz) throws IOException {
        try (Stream<Path> todos = Files.walk(raiz)) {
            return todos.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                    .sorted(Comparator.comparing(p -> relativo(raiz, p)))
                    .toList();
        }
    }

    private static String relativo(Path raiz, Path arquivo) {
        return raiz.relativize(arquivo).toString().replace('\\', '/');
    }

    private static boolean dentroDeAnexos(String rel) {
        return rel.startsWith("anexos/") || rel.contains("/anexos/");
    }

    private static String lerTexto(Path arquivo) throws IOException {
        if (Files.size(arquivo) > Documento.MAX_BYTES) throw new DadosInvalidosException("arquivo passa de 1 MB");
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(Files.readAllBytes(arquivo))).toString();
        } catch (CharacterCodingException e) {
            throw new DadosInvalidosException("arquivo nao esta em UTF-8");
        }
    }

    private static Instant dataDoArquivo(Path arquivo) throws IOException {
        return Files.getLastModifiedTime(arquivo).toInstant();
    }
}
