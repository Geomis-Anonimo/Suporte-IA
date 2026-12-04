package dev.api.docs.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.api.docs.BeansDeTeste;
import dev.api.docs.core.application.AnexoService;
import dev.api.docs.core.application.ContatoService;
import dev.api.docs.core.application.DocumentoService;
import dev.api.docs.core.domain.Anexo;
import dev.api.docs.infra.exportacao.ExportadorZip;
import dev.api.docs.infra.importacao.ImportadorDocs;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Importacao de uma pasta docs/ de exemplo e a volta pelo exportador (o .zip tem os mesmos bytes da pasta). */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(BeansDeTeste.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ImportadorDocsTest {
    @TempDir
    Path docs;

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    DocumentoService documentos;
    @Autowired
    AnexoService anexos;
    @Autowired
    ContatoService contatos;
    @Autowired
    ExportadorZip exportador;

    private ImportadorDocs importador;
    private final Map<String, byte[]> originais = new HashMap<>();

    @BeforeEach
    void preparar() throws Exception {
        jdbc.execute("TRUNCATE documento, documento_versao, anexo, contato RESTART IDENTITY CASCADE");
        importador = new ImportadorDocs(documentos, anexos, contatos, new ObjectMapper());
        escrever("INDEX.md", "# Indice antigo");
        escrever("guardian/dailies/2026-11-16-daily.md", "# Daily 16/11\r\nLinha com CRLF e acentuação.");
        escrever("guardian/projects/mp/README.md", "# Mercado Pago");
        escrever("guardian/projects/mp/reunioes/2026-12-04-pentest.md", "# Pentest");
        escrever("guardian/projects/mp/anexos/2026-12-04-pentest-resumo.pdf", "%PDF-1.7 resumo");
        escrever("guardian/projects/mp/anexos/fluxo.html", "<html><body>fluxo</body></html>");
        escrever("guardian/infra/vazou.md", "# Vazou\nghp_" + "z".repeat(36));
        escrever("guardian/planilha.xlsx", "PK nao suportado");
        escrever("contatos.json", """
                {"_aviso": "texto", "guardian": [{"nome": "Ana", "email": "ana@exemplo.com"}],
                 "devops": [{"nome": "Bia", "email": "bia@exemplo.com", "obs": "plantao"}]}""");
    }

    private void escrever(String rel, String conteudo) throws Exception {
        Path p = docs.resolve(rel);
        Files.createDirectories(p.getParent());
        byte[] bytes = conteudo.getBytes(StandardCharsets.UTF_8);
        Files.write(p, bytes);
        originais.put(rel, bytes);
    }

    @Test
    void importaUmaVezSoERelataPuladosERecusados() throws Exception {
        ImportadorDocs.Relatorio r = importador.importar(docs);

        assertThat(r.notas()).isEqualTo(3);
        assertThat(r.anexos()).isEqualTo(2);
        assertThat(r.contatos()).isEqualTo(2);
        assertThat(r.pulados()).singleElement().asString().startsWith("INDEX.md");
        assertThat(r.recusados()).hasSize(2)
                .anySatisfy(m -> assertThat(m).startsWith("guardian/infra/vazou.md").contains("TOKEN_GITHUB"))
                .anySatisfy(m -> assertThat(m).startsWith("guardian/planilha.xlsx"));
        // o anexo com data foi para a ata da mesma data; o sem data, para o README do projeto
        long ata = documentos.obterPorCaminho("guardian/projects/mp/reunioes/2026-12-04-pentest.md").id();
        long readme = documentos.obterPorCaminho("guardian/projects/mp/README.md").id();
        assertThat(nomes(ata)).containsExactly("2026-12-04-pentest-resumo.pdf");
        assertThat(nomes(readme)).containsExactly("fluxo.html");

        ImportadorDocs.Relatorio deNovo = importador.importar(docs);
        assertThat(deNovo.notas() + deNovo.anexos() + deNovo.contatos()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM documento", Long.class)).isEqualTo(3);
    }

    @Test
    void exportacaoDevolveOsMesmosBytesDaPastaOriginal() throws Exception {
        importador.importar(docs);
        ByteArrayOutputStream zip = new ByteArrayOutputStream();
        exportador.exportar(zip);

        Map<String, byte[]> exportados = new HashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip.toByteArray()))) {
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) exportados.put(e.getName(), in.readAllBytes());
        }
        for (String rel : List.of("guardian/dailies/2026-11-16-daily.md", "guardian/projects/mp/README.md",
                "guardian/projects/mp/reunioes/2026-12-04-pentest.md", "guardian/projects/mp/anexos/2026-12-04-pentest-resumo.pdf",
                "guardian/projects/mp/anexos/fluxo.html")) {
            assertThat(exportados.get(rel)).as(rel).isEqualTo(originais.get(rel));
        }
        assertThat(exportados).doesNotContainKeys("INDEX.md", "guardian/infra/vazou.md");
        assertThat(new String(exportados.get("contatos.json"), StandardCharsets.UTF_8)).contains("ana@exemplo.com", "plantao");
    }

    private List<String> nomes(long documentoId) {
        return anexos.listar(documentoId).stream().map(Anexo::nome).toList();
    }
}
