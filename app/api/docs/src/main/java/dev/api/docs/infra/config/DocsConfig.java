package dev.api.docs.infra.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.api.docs.core.application.AnexoService;
import dev.api.docs.core.application.ContatoService;
import dev.api.docs.core.application.DocumentoService;
import dev.api.docs.core.application.port.AnexoRepository;
import dev.api.docs.core.application.port.ContatoRepository;
import dev.api.docs.core.application.port.DocumentoRepository;
import dev.api.docs.infra.exportacao.ExportadorZip;
import dev.api.docs.infra.persistence.AnexoJpaRepository;
import dev.api.docs.infra.persistence.ContatoJpaRepository;
import dev.api.docs.infra.persistence.DocumentoJpaRepository;
import dev.api.docs.infra.persistence.DocumentoVersaoJpaRepository;
import dev.api.docs.infra.persistence.JpaAnexoRepository;
import dev.api.docs.infra.persistence.JpaContatoRepository;
import dev.api.docs.infra.persistence.JpaDocumentoRepository;
import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.port.UsuarioAtualPort;
import dev.api.shared.core.seguranca.DetectorDeSegredos;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Modulo docs: liga as portas do core aos adaptadores. RelogioPort e DetectorDeSegredos vem do modulo shared;
 * UsuarioAtualPort (quem esta logado, para isolar os dados por usuario) vem do modulo acesso.
 */
@Configuration
public class DocsConfig {

    @Bean
    DocumentoRepository documentoRepository(DocumentoJpaRepository jpa, DocumentoVersaoJpaRepository versoes,
                                            UsuarioAtualPort usuario) {
        return new JpaDocumentoRepository(jpa, versoes, usuario);
    }

    @Bean
    AnexoRepository anexoRepository(AnexoJpaRepository jpa, UsuarioAtualPort u) { return new JpaAnexoRepository(jpa, u); }

    @Bean
    ContatoRepository contatoRepository(ContatoJpaRepository jpa, UsuarioAtualPort u) { return new JpaContatoRepository(jpa, u); }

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
}
