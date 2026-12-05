package dev.api.acesso.infra.config;

import dev.api.acesso.core.application.AdminInicialService;
import dev.api.acesso.core.application.AdminService;
import dev.api.acesso.core.application.Auditoria;
import dev.api.acesso.core.application.CodigoService;
import dev.api.acesso.core.application.ContaService;
import dev.api.acesso.core.application.CredencialService;
import dev.api.acesso.core.application.EscadaService;
import dev.api.acesso.core.application.LimpezaService;
import dev.api.acesso.core.application.LoginService;
import dev.api.acesso.core.application.SenhaService;
import dev.api.acesso.core.application.port.AcessoLogRepository;
import dev.api.acesso.core.application.port.CodificadorDeSenha;
import dev.api.acesso.core.application.port.CodigoRepository;
import dev.api.acesso.core.application.port.EmailPort;
import dev.api.acesso.core.application.port.SessaoRepository;
import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.infra.email.EmailSmtp;
import dev.api.acesso.infra.jobs.LimpezaAcessoJob;
import dev.api.acesso.infra.persistence.AcessoLogJpaRepository;
import dev.api.acesso.infra.persistence.AparelhoJpaRepository;
import dev.api.acesso.infra.persistence.CodigoJpaRepository;
import dev.api.acesso.infra.persistence.EscadaJpaRepository;
import dev.api.acesso.infra.persistence.IpBloqueadoJpaRepository;
import dev.api.acesso.infra.persistence.JpaAcessoLogRepository;
import dev.api.acesso.infra.persistence.JpaCodigoRepository;
import dev.api.acesso.infra.persistence.JpaEscadaRepository;
import dev.api.acesso.infra.persistence.JpaSessaoRepository;
import dev.api.acesso.infra.persistence.JpaUsuarioRepository;
import dev.api.acesso.infra.persistence.SessaoJpaRepository;
import dev.api.acesso.infra.persistence.TokenPessoalJpaRepository;
import dev.api.acesso.infra.persistence.UsuarioJpaRepository;
import dev.api.acesso.infra.web.CodificadorBcrypt;
import dev.api.acesso.infra.web.ComoUsuarioNaSessao;
import dev.api.acesso.infra.web.UsuarioAtualDaRequisicao;
import dev.api.shared.core.port.ComoUsuarioPort;
import dev.api.shared.core.port.NotificadorPort;
import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.port.UsuarioAtualPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.javamail.JavaMailSender;

/** Modulo acesso: liga as portas do core aos adaptadores. Regras HTTP de seguranca em infra/web/SegurancaConfig. */
@Configuration
public class AcessoConfig {

    // ---- adaptadores

    @Bean
    UsuarioRepository usuarioRepository(UsuarioJpaRepository jpa) { return new JpaUsuarioRepository(jpa); }

    @Bean
    CodigoRepository codigoRepository(CodigoJpaRepository jpa) { return new JpaCodigoRepository(jpa); }

    @Bean
    JpaEscadaRepository escadaRepository(EscadaJpaRepository escadas, IpBloqueadoJpaRepository ips) {
        return new JpaEscadaRepository(escadas, ips);
    }

    @Bean
    SessaoRepository sessaoRepository(SessaoJpaRepository s, AparelhoJpaRepository a, TokenPessoalJpaRepository t) {
        return new JpaSessaoRepository(s, a, t);
    }

    @Bean
    AcessoLogRepository acessoLogRepository(AcessoLogJpaRepository jpa) { return new JpaAcessoLogRepository(jpa); }

    @Bean
    CodificadorDeSenha codificadorDeSenha() { return new CodificadorBcrypt(); }

    @Bean
    EmailPort emailPort(ObjectProvider<JavaMailSender> smtp, @Value("${spring.mail.host:}") String host,
                        @Value("${spring.mail.username:}") String remetente) {
        return new EmailSmtp(host.isBlank() ? null : smtp.getIfAvailable(), remetente);
    }

    /** Quem esta logado: usado pelos adaptadores de todos os modulos para isolar os dados por usuario. */
    @Bean
    UsuarioAtualPort usuarioAtual() { return new UsuarioAtualDaRequisicao(); }

    /** Para o bot do Discord: roda como o usuario, com uma sessao curta apagada no fim. */
    @Bean
    ComoUsuarioPort comoUsuario(UsuarioRepository usuarios, CredencialService credenciais) {
        return new ComoUsuarioNaSessao(usuarios, credenciais);
    }

    // ---- casos de uso

    @Bean
    Auditoria auditoria(AcessoLogRepository log, RelogioPort relogio) { return new Auditoria(log, relogio); }

    @Bean
    EscadaService escadaService(JpaEscadaRepository repo, UsuarioRepository usuarios, NotificadorPort notificador,
                                Auditoria auditoria, RelogioPort relogio) {
        return new EscadaService(repo, repo, usuarios, notificador, auditoria, relogio);
    }

    @Bean
    CodigoService codigoService(CodigoRepository codigos, EmailPort email, RelogioPort relogio) {
        return new CodigoService(codigos, email, relogio);
    }

    @Bean
    CredencialService credencialService(SessaoRepository repo, UsuarioRepository usuarios, RelogioPort relogio) {
        return new CredencialService(repo, usuarios, relogio);
    }

    @Bean
    LoginService loginService(UsuarioRepository u, CodificadorDeSenha s, EscadaService e, CodigoService c,
                              CredencialService cr, Auditoria a, RelogioPort r) {
        return new LoginService(u, s, e, c, cr, a, r);
    }

    @Bean
    SenhaService senhaService(UsuarioRepository u, CodificadorDeSenha s, CodigoService c, EscadaService e,
                              CredencialService cr, Auditoria a) {
        return new SenhaService(u, s, c, e, cr, a);
    }

    @Bean
    ContaService contaService(UsuarioRepository u, SenhaService s, CredencialService c, Auditoria a, RelogioPort r) {
        return new ContaService(u, s, c, a, r);
    }

    @Bean
    AdminService adminService(UsuarioRepository u, CredencialService c, EscadaService e, JpaEscadaRepository ips,
                              AcessoLogRepository log, EmailPort email, Auditoria a, RelogioPort r,
                              @Value("${acesso.endereco-do-app}") String enderecoDoApp) {
        return new AdminService(u, c, e, ips, log, email, a, r, enderecoDoApp);
    }

    @Bean
    LimpezaService limpezaService(SessaoRepository s, CodigoRepository c, JpaEscadaRepository e, AcessoLogRepository l,
                                  RelogioPort r) {
        return new LimpezaService(s, c, e, l, r);
    }

    @Bean
    @ConditionalOnProperty(name = "acesso.limpeza.ativa", havingValue = "true", matchIfMissing = true)
    LimpezaAcessoJob limpezaAcessoJob(LimpezaService limpeza) { return new LimpezaAcessoJob(limpeza); }

    // ---- na subida

    /** Primeira subida (nenhuma conta): cria o ADMIN inicial (id 1) a partir do ambiente. */
    @Bean
    ApplicationRunner adminInicial(UsuarioRepository usuarios, RelogioPort relogio,
                                   @Value("${acesso.admin-inicial.email:}") String email,
                                   @Value("${acesso.admin-inicial.nome:}") String nome) {
        return args -> new AdminInicialService(usuarios, relogio).garantir(email, nome);
    }

    @Bean
    @Profile("criar-token")
    CriarTokenRunner criarTokenRunner(UsuarioRepository usuarios, CredencialService credenciais,
                                      @Value("${token.email:${acesso.admin-inicial.email:}}") String email,
                                      @Value("${token.nome:claude-code}") String nome,
                                      @Value("${token.dias:90}") int dias) {
        return new CriarTokenRunner(usuarios, credenciais, email, nome, dias);
    }
}
