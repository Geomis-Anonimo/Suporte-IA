package dev.api.docs.infra;

import static org.assertj.core.api.Assertions.assertThat;

import dev.api.docs.BeansDeTeste;
import dev.api.docs.core.application.AnexoService;
import dev.api.docs.core.application.ContatoService;
import dev.api.docs.core.application.ContatoService.ContatoDados;
import dev.api.docs.core.application.DocumentoService;
import dev.api.docs.core.application.DocumentoService.NovaNota;
import dev.api.docs.infra.exportacao.ExportadorZip;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** A exportacao devolve a estrutura de pastas com os mesmos bytes gravados (backup legivel). */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(BeansDeTeste.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ExportadorZipTest {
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

    @BeforeEach
    void limpar() {
        jdbc.execute("TRUNCATE documento, documento_versao, anexo, contato RESTART IDENTITY CASCADE");
    }

    @Test
    void exportaNotasAnexosEContatosComOsMesmosBytes() throws Exception {
        String daily = "# Daily 16/11\r\nLinha com CRLF e acentuação.";
        byte[] pdf = "%PDF-1.7 resumo".getBytes(StandardCharsets.US_ASCII);
        documentos.criar(new NovaNota("guardian/dailies/2026-11-16-daily.md", daily, null));
        long ata = documentos.criar(new NovaNota("guardian/projects/mp/reunioes/2026-12-04-pentest.md", "# Pentest", null)).id();
        anexos.anexar(ata, "2026-12-04-resumo.pdf", pdf);
        long lixo = documentos.criar(new NovaNota("guardian/lixo.md", "# Lixo", null)).id();
        documentos.excluir(lixo);
        contatos.criar(new ContatoDados("devops", "Bia", "bia@exemplo.com", "plantao"));

        ByteArrayOutputStream zip = new ByteArrayOutputStream();
        exportador.exportar(zip);

        Map<String, byte[]> exportados = new HashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip.toByteArray()))) {
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) exportados.put(e.getName(), in.readAllBytes());
        }
        assertThat(exportados.get("guardian/dailies/2026-11-16-daily.md")).isEqualTo(daily.getBytes(StandardCharsets.UTF_8));
        assertThat(exportados.get("guardian/projects/mp/anexos/2026-12-04-resumo.pdf")).isEqualTo(pdf);
        assertThat(exportados).containsKey("guardian/projects/mp/reunioes/2026-12-04-pentest.md")
                .doesNotContainKey("guardian/lixo.md");
        assertThat(new String(exportados.get("contatos.json"), StandardCharsets.UTF_8)).contains("bia@exemplo.com", "plantao");
    }
}
