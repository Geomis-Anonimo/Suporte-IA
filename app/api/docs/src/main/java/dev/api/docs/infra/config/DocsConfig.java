package dev.api.docs.infra.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.api.docs.core.application.AnexoService;
import dev.api.docs.core.application.ContatoService;
import dev.api.docs.core.application.DocumentoService;
import dev.api.docs.core.application.port.AnexoRepository;
import dev.api.docs.core.application.port.ContatoRepository;
import dev.api.docs.core.application.port.DocumentoRepository;
import dev.api.docs.infra.exportacao.ExportadorZip;
import dev.api.docs.infra.importacao.ImportadorDocs;
import dev.api.docs.infra.importacao.ImportarDocsRunner;
import dev.api.docs.infra.persistence.AnexoJpaRepository;
import dev.api.docs.infra.persistence.ContatoJpaRepository;
import dev.api.docs.infra.persistence.DocumentoJpaRepository;
import dev.api.docs.infra.persistence.DocumentoVersaoJpaRepository;
import dev.api.docs.infra.persistence.JpaAnexoRepository;
import dev.api.docs.infra.persistence.JpaContatoRepository;
import dev.api.docs.infra.persistence.JpaDocumentoRepository;
import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.seguranca.DetectorDeSegredos;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Modulo docs: liga as portas do core aos adaptadores. RelogioPort e DetectorDeSegredos vem do modulo shared. */
@Configuration
public class DocsConfig {

    @Bean
    DocumentoRepository documentoRepository(DocumentoJpaRepository jpa, DocumentoVersaoJpaRepository versoes) {
        return new JpaDocumentoRepository(jpa, versoes);
    }

    @Bean
    AnexoRepository anexoRepository(AnexoJpaRepository jpa) { return new JpaAnexoRepository(jpa); }

    @Bean
    ContatoRepository contatoRepository(ContatoJpaRepository jpa) { return new JpaContatoRepository(jpa); }

    @Bean
    DocumentoService documentoService(DocumentoRepository repo, RelogioPort relogio, DetectorDeSegredos detector) {
        return new DocumentoService(repo, relogio, detector);
    }

    @Bean
    AnexoService anexoService(AnexoRepository anexos, DocumentoRepository documentos, RelogioPort relogio,
                              DetectorDeSegredos detector) {
        return new AnexoService(anexos, documentos, relogio, detector);
    }

    @Bean
    ContatoService contatoService(ContatoRepository repo) { return new ContatoService(repo); }

    @Bean
    ExportadorZip exportadorZip(DocumentoService d, AnexoService a, ContatoService c, ObjectMapper json) {
        return new ExportadorZip(d, a, c, json);
    }

    /** So existe com o perfil importar-docs (importacao unica da antiga pasta docs/). */
    @Bean
    @Profile("importar-docs")
    ImportarDocsRunner importarDocsRunner(DocumentoService d, AnexoService a, ContatoService c, ObjectMapper json,
                                          @Value("${docs.importar.pasta:/importar}") String pasta) {
        return new ImportarDocsRunner(new ImportadorDocs(d, a, c, json), Path.of(pasta));
    }
}
