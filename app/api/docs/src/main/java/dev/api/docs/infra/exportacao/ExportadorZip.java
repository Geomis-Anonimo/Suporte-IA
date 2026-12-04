package dev.api.docs.infra.exportacao;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.api.docs.core.application.AnexoService;
import dev.api.docs.core.application.ContatoService;
import dev.api.docs.core.application.DocumentoService;
import dev.api.docs.core.domain.Anexo;
import dev.api.docs.core.domain.Contato;
import dev.api.docs.core.domain.Documento;
import dev.api.docs.core.domain.ResumoDocumento;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Gera um .zip com a mesma estrutura da antiga pasta docs/: cada nota no seu caminho, os anexos em
 * {@code <projeto>/anexos/} e o contatos.json. Serve de backup legivel; o original continua no banco.
 * Os nomes ja foram validados (caminho e nome de anexo), entao nao ha como gerar entrada fora da pasta.
 */
public class ExportadorZip {
    private final DocumentoService documentos;
    private final AnexoService anexos;
    private final ContatoService contatos;
    private final ObjectMapper json;

    public ExportadorZip(DocumentoService documentos, AnexoService anexos, ContatoService contatos, ObjectMapper json) {
        this.documentos = documentos;
        this.anexos = anexos;
        this.contatos = contatos;
        this.json = json;
    }

    public void exportar(OutputStream saida) throws IOException {
        Set<String> escritos = new HashSet<>();
        try (ZipOutputStream zip = new ZipOutputStream(saida, StandardCharsets.UTF_8)) {
            for (ResumoDocumento resumo : documentos.ativas()) {
                Documento nota = documentos.obter(resumo.id());
                escrever(zip, escritos, nota.caminho().valor(), nota.conteudoMd().getBytes(StandardCharsets.UTF_8));
                for (Anexo anexo : anexos.listar(nota.id())) {
                    String pasta = nota.caminho().pastaDeAnexos() + "/";
                    String nome = escritos.contains(pasta + anexo.nome()) ? nota.id() + "-" + anexo.nome() : anexo.nome();
                    escrever(zip, escritos, pasta + nome, anexos.baixar(anexo.id()).dados());
                }
            }
            List<Contato> lista = contatos.listar(null);
            if (!lista.isEmpty())
                escrever(zip, escritos, "contatos.json", json.writerWithDefaultPrettyPrinter().writeValueAsBytes(agrupar(lista)));
        }
    }

    /** Mesmo formato do antigo contatos.json: { "grupo": [ { "nome", "email", "obs" } ] }. */
    private static Map<String, List<Map<String, String>>> agrupar(List<Contato> lista) {
        Map<String, List<Map<String, String>>> porGrupo = new LinkedHashMap<>();
        for (Contato c : lista) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("nome", c.nome());
            item.put("email", c.email());
            if (c.obs() != null) item.put("obs", c.obs());
            porGrupo.computeIfAbsent(c.grupo(), g -> new ArrayList<>()).add(item);
        }
        return porGrupo;
    }

    private static void escrever(ZipOutputStream zip, Set<String> escritos, String nome, byte[] dados) throws IOException {
        escritos.add(nome);
        zip.putNextEntry(new ZipEntry(nome));
        zip.write(dados);
        zip.closeEntry();
    }
}
