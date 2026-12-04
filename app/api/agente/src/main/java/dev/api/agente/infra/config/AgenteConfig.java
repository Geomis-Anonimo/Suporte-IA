package dev.api.agente.infra.config;

import dev.api.agente.core.application.ModeloIAProtegido;
import dev.api.agente.core.application.ProvedorService;
import dev.api.agente.core.application.SegredosDoUsuario;
import dev.api.agente.core.application.port.CatalogoDeModelos;
import dev.api.agente.core.application.port.CifraPort;
import dev.api.agente.core.application.port.ModeloIA;
import dev.api.agente.core.application.port.VerificadorDeEndereco;
import dev.api.agente.core.application.protecao.ProtecaoDeSaida;
import dev.api.agente.infra.ia.CatalogoOpenRouter;
import dev.api.agente.infra.ia.CifraAesGcm;
import dev.api.agente.infra.ia.ModeloOpenAiCompativel;
import dev.api.agente.infra.ia.VerificadorDns;
import dev.api.agente.infra.persistence.JpaProvedorRepository;
import dev.api.agente.infra.persistence.ProvedorJpaRepository;
import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.port.UsuarioAtualPort;
import dev.api.shared.core.seguranca.DetectorDeSegredos;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Modulo agente: liga as portas aos adaptadores. O unico bean de {@link ModeloIA} e o {@link ModeloIAProtegido}; o
 * adaptador de verdade (Spring AI) e criado aqui dentro e nunca vira bean, entao nada no sistema fala com o modelo
 * sem passar pelo proxy de saida.
 */
@Configuration
public class AgenteConfig {

    @Bean
    JpaProvedorRepository provedorRepository(ProvedorJpaRepository jpa, UsuarioAtualPort usuario, RelogioPort relogio) {
        return new JpaProvedorRepository(jpa, usuario, relogio);
    }

    @Bean
    CifraPort cifra(@Value("${agente.chave-mestra:}") String chaveMestra) { return new CifraAesGcm(chaveMestra); }

    @Bean
    VerificadorDeEndereco verificadorDeEndereco() { return new VerificadorDns(); }

    @Bean
    SegredosDoUsuario segredosDoUsuario(JpaProvedorRepository repo, CifraPort cifra, UsuarioAtualPort usuario) {
        return new SegredosDoUsuario(repo, cifra, usuario);
    }

    @Bean
    ModeloIA modeloIA(SegredosDoUsuario segredos, JpaProvedorRepository uso, DetectorDeSegredos detector) {
        return new ModeloIAProtegido(new ModeloOpenAiCompativel(segredos), new ProtecaoDeSaida(detector), segredos, uso);
    }

    @Bean
    CatalogoDeModelos catalogoDeModelos(SegredosDoUsuario segredos) { return new CatalogoOpenRouter(segredos); }

    @Bean
    ProvedorService provedorService(JpaProvedorRepository repo, CifraPort cifra, VerificadorDeEndereco verificador,
                                    ModeloIA modelo, CatalogoDeModelos catalogo, UsuarioAtualPort usuario, RelogioPort relogio) {
        return new ProvedorService(repo, cifra, verificador, modelo, catalogo, repo, usuario, relogio);
    }
}
