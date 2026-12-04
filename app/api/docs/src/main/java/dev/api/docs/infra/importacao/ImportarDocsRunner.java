package dev.api.docs.infra.importacao;

import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

/**
 * Roda o {@link ImportadorDocs} uma vez, na subida, e so com o perfil {@code importar-docs} (nao existe rota
 * HTTP para importar). O relatorio sai no log: so caminhos e motivos, nunca conteudo.
 */
public class ImportarDocsRunner implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(ImportarDocsRunner.class);

    private final ImportadorDocs importador;
    private final Path pasta;

    public ImportarDocsRunner(ImportadorDocs importador, Path pasta) {
        this.importador = importador;
        this.pasta = pasta;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        LOG.info("Importando notas de {} ...", pasta);
        ImportadorDocs.Relatorio r = importador.importar(pasta);
        r.pulados().forEach(p -> LOG.info("PULADO   {}", p));
        r.recusados().forEach(p -> LOG.warn("RECUSADO {}", p));
        LOG.info("Importacao concluida: {} notas, {} anexos, {} contatos; {} pulados, {} recusados.",
                r.notas(), r.anexos(), r.contatos(), r.pulados().size(), r.recusados().size());
    }
}
