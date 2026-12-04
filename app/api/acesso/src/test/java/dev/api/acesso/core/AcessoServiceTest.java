package dev.api.acesso.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.api.acesso.BeansDeTeste;
import dev.api.acesso.BeansDeTeste.EmailDeTeste;
import dev.api.acesso.BeansDeTeste.NotificadorDeTeste;
import dev.api.acesso.BeansDeTeste.RelogioDeTeste;
import dev.api.acesso.core.application.AcessoNegadoException;
import dev.api.acesso.core.application.AdminInicialService;
import dev.api.acesso.core.application.AdminService;
import dev.api.acesso.core.application.AdminService.DadosUsuario;
import dev.api.acesso.core.application.CredencialService;
import dev.api.acesso.core.application.LoginService;
import dev.api.acesso.core.application.LoginService.CodigoEnviado;
import dev.api.acesso.core.application.LoginService.Entrou;
import dev.api.acesso.core.application.LoginService.Origem;
import dev.api.acesso.core.application.SenhaService;
import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.Papel;
import dev.api.shared.core.ConflitoException;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Login, escada de espera, codigo, aparelho confiavel, token pessoal e travas do admin, num Postgres real. */
@DataJpaTest(properties = {
        "acesso.admin-inicial.email=admin@exemplo.com", "acesso.admin-inicial.nome=Admin",
        "acesso.endereco-do-app=https://app.exemplo", "acesso.limpeza.ativa=false"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(BeansDeTeste.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AcessoServiceTest {
    private static final String EMAIL = "admin@exemplo.com";
    private static final String SENHA = "uma frase longa e segura";
    private static final Origem PC = new Origem("10.0.0.1", "Firefox", false);
    private static final Origem OUTRO_IP = new Origem("10.0.0.2", "Firefox", false);

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    UsuarioRepository usuarios;
    @Autowired
    LoginService login;
    @Autowired
    SenhaService senhas;
    @Autowired
    CredencialService credenciais;
    @Autowired
    AdminService admin;
    @Autowired
    RelogioDeTeste relogio;
    @Autowired
    EmailDeTeste email;
    @Autowired
    NotificadorDeTeste notificador;

    @BeforeEach
    void preparar() {
        jdbc.execute("TRUNCATE usuario, codigo_verificacao, escada_tentativas, ip_bloqueado, sessao, aparelho_confiavel, "
                + "token_pessoal, acesso_log RESTART IDENTITY CASCADE");
        email.enviados.clear();
        notificador.mensagens.clear();
        relogio.adiantar(Duration.ofDays(1)); // sem sobra de limite de reenvio entre testes
        new AdminInicialService(usuarios, relogio).garantir(EMAIL, "Admin");
        definirSenha(EMAIL, SENHA);
    }

    private void definirSenha(String paraEmail, String senha) {
        String desafio = senhas.pedirCodigo(paraEmail, PC.ip());
        senhas.definirComCodigo(desafio, email.ultimoCodigo(), senha, PC.ip());
        relogio.adiantar(Duration.ofMinutes(2));
    }

    /** Login completo (senha + codigo). */
    private Entrou entrar(Origem origem, boolean confiarAparelho) {
        var r = (CodigoEnviado) login.entrar(EMAIL, SENHA, null, origem);
        return login.confirmarCodigo(r.desafio(), email.ultimoCodigo(), confiarAparelho, origem);
    }

    private void errarSenha(int vezes, Origem origem) {
        for (int i = 0; i < vezes; i++)
            assertThatThrownBy(() -> login.entrar(EMAIL, "senha errada de proposito", null, origem))
                    .isInstanceOf(AcessoNegadoException.class);
    }

    @Test
    void adminInicialTemId1ELoginCompletoCriaUmaSessaoQueAutentica() {
        assertThat(usuarios.buscarPorEmail(EMAIL).orElseThrow().id()).isEqualTo(1L);

        Entrou e = entrar(PC, false);

        var autenticado = credenciais.autenticar(e.sessao()).orElseThrow();
        assertThat(autenticado.usuarioId()).isEqualTo(1L);
        assertThat(autenticado.papel()).isEqualTo(Papel.ADMIN);
        assertThat(autenticado.viaSessao()).isTrue();
        assertThat(e.expiraEm()).isEqualTo(relogio.agora().plus(CredencialService.INATIVIDADE_NAVEGADOR));
        assertThat(e.aparelho()).isNull();
        login.sair(e.sessao());
        assertThat(credenciais.autenticar(e.sessao())).isEmpty();
    }

    @Test
    void escadaRecusaAteASenhaCertaEDuranteAEsperaNaoContaErro() {
        errarSenha(5, PC);
        // em espera: ate a senha certa e recusada, e as tentativas nao sobem a escada
        assertThatThrownBy(() -> login.entrar(EMAIL, SENHA, null, PC)).isInstanceOf(AcessoNegadoException.class);
        errarSenha(3, PC);

        relogio.adiantar(Duration.ofMinutes(5).plusSeconds(1));
        errarSenha(4, PC); // 9 erros contados (os 3 durante a espera nao contaram)
        assertThat(login.entrar(EMAIL, SENHA, null, PC)).isInstanceOf(CodigoEnviado.class);
    }

    @Test
    void loginCompletoZeraAEscadaEContaEmEsperaRecusaDeQualquerIp() {
        errarSenha(4, PC);
        entrar(PC, false); // zera conta e IP
        errarSenha(4, OUTRO_IP);
        relogio.adiantar(Duration.ofMinutes(2));
        assertThat(login.entrar(EMAIL, SENHA, null, PC)).isInstanceOf(CodigoEnviado.class); // 4 + 4 nao somou

        errarSenha(1, OUTRO_IP); // conta chega a 5: espera para qualquer IP
        relogio.adiantar(Duration.ofMinutes(2));
        assertThatThrownBy(() -> login.entrar(EMAIL, SENHA, null, new Origem("10.0.0.3", "x", false)))
                .isInstanceOf(AcessoNegadoException.class);
    }

    @Test
    void noDecimoQuintoErroAvisaODonoSemExporSenha() {
        errarSenha(5, PC);
        relogio.adiantar(Duration.ofMinutes(6));
        errarSenha(5, PC);
        relogio.adiantar(Duration.ofMinutes(31));
        errarSenha(5, PC);

        assertThat(notificador.mensagens).isNotEmpty()
                .anySatisfy(m -> assertThat(m).contains("15 tentativas", "conta *Admin*", "10.0.0.1"))
                .allSatisfy(m -> assertThat(m).doesNotContain("senha errada de proposito"));
    }

    @Test
    void ipBloqueadoNaoEntraNemComASenhaCertaEOutroIpEntra() {
        admin.bloquearIp(1, PC.ip(), "teste");
        assertThatThrownBy(() -> login.entrar(EMAIL, SENHA, null, PC)).isInstanceOf(AcessoNegadoException.class);
        assertThat(login.entrar(EMAIL, SENHA, null, OUTRO_IP)).isInstanceOf(CodigoEnviado.class);
    }

    @Test
    void codigoErradoCincoVezesMorreEDesafioDeOutroNaoServe() {
        var r = (CodigoEnviado) login.entrar(EMAIL, SENHA, null, PC);
        String certo = email.ultimoCodigo();
        String errado = certo.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++)
            assertThatThrownBy(() -> login.confirmarCodigo(r.desafio(), errado, false, OUTRO_IP))
                    .isInstanceOf(AcessoNegadoException.class);
        relogio.adiantar(Duration.ofMinutes(6)); // passa a espera dos 5 erros
        assertThatThrownBy(() -> login.confirmarCodigo(r.desafio(), certo, false, PC)).isInstanceOf(AcessoNegadoException.class);
        assertThatThrownBy(() -> login.confirmarCodigo("desafio-inventado", certo, false, PC))
                .isInstanceOf(AcessoNegadoException.class);
    }

    @Test
    void codigoVenceEmDezMinutosESoServeUmaVez() {
        var r = (CodigoEnviado) login.entrar(EMAIL, SENHA, null, PC);
        String codigo = email.ultimoCodigo();
        relogio.adiantar(Duration.ofMinutes(10).plusSeconds(1));
        assertThatThrownBy(() -> login.confirmarCodigo(r.desafio(), codigo, false, PC)).isInstanceOf(AcessoNegadoException.class);

        relogio.adiantar(Duration.ofMinutes(1));
        var r2 = (CodigoEnviado) login.entrar(EMAIL, SENHA, null, PC);
        String codigo2 = email.ultimoCodigo();
        login.confirmarCodigo(r2.desafio(), codigo2, false, PC);
        assertThatThrownBy(() -> login.confirmarCodigo(r2.desafio(), codigo2, false, PC)).isInstanceOf(AcessoNegadoException.class);
    }

    @Test
    void aparelhoConfiavelPulaOCodigoEDaSessaoLongaNaPwa() {
        Origem celular = new Origem("10.0.0.9", "PWA", true);
        Entrou primeiro = entrar(celular, true);
        assertThat(primeiro.aparelho()).isNotBlank();
        assertThat(primeiro.expiraEm()).isEqualTo(relogio.agora().plus(CredencialService.INATIVIDADE_PWA));

        var segundo = login.entrar(EMAIL, SENHA, primeiro.aparelho(), celular);
        assertThat(segundo).isInstanceOf(Entrou.class);
        // aparelho inventado nao pula o codigo
        relogio.adiantar(Duration.ofMinutes(2)); // limite de 1 codigo por minuto
        assertThat(login.entrar(EMAIL, SENHA, "aparelho-inventado", celular)).isInstanceOf(CodigoEnviado.class);
    }

    @Test
    void tokenPessoalAutenticaSemSessaoEPodeSerRevogadoOuVencer() {
        var criado = credenciais.criarToken(1, "claude-code", 30);
        assertThat(criado.valor()).startsWith("pat_");
        assertThat(criado.token().prefixo()).isEqualTo(criado.valor().substring(0, 10));

        var a = credenciais.autenticar(criado.valor()).orElseThrow();
        assertThat(a.viaSessao()).isFalse();
        assertThat(a.usuarioId()).isEqualTo(1L);

        credenciais.revogarToken(criado.token().id(), 1);
        assertThat(credenciais.autenticar(criado.valor())).isEmpty();

        var outro = credenciais.criarToken(1, "curto", 1);
        relogio.adiantar(Duration.ofDays(1).plusSeconds(1));
        assertThat(credenciais.autenticar(outro.valor())).isEmpty();
        assertThatThrownBy(() -> credenciais.criarToken(1, "longo", 91)).hasMessageContaining("90");
    }

    @Test
    void trocarSenhaEncerraSessoesAparelhosETokens() {
        Entrou e = entrar(PC, true);
        var token = credenciais.criarToken(1, "claude", 30);

        senhas.trocar(1, SENHA, "outra frase longa e segura", PC.ip());

        assertThat(credenciais.autenticar(e.sessao())).isEmpty();
        assertThat(credenciais.autenticar(token.valor())).isEmpty();
        assertThat(credenciais.aparelhos(1)).isEmpty();
        assertThatThrownBy(() -> senhas.trocar(1, "senha errada", "mais uma frase longa", PC.ip()))
                .hasMessageContaining("senha atual incorreta");
    }

    @Test
    void primeiroAcessoNaoRevelaSeOEmailExiste() {
        int antes = email.enviados.size();
        String desafio = senhas.pedirCodigo("ninguem@exemplo.com", PC.ip());
        assertThat(desafio).hasSize(43);
        assertThat(email.enviados).hasSize(antes);
        assertThatThrownBy(() -> senhas.definirComCodigo(desafio, "123456", "uma senha qualquer longa", PC.ip()))
                .isInstanceOf(AcessoNegadoException.class);
        assertThatThrownBy(() -> senhas.definirComCodigo(desafio, "123456", "curta", PC.ip()))
                .hasMessageContaining("12 caracteres");
    }

    @Test
    void travasDoAdminEContaDesativadaPerdeOAcessoNaHora() {
        assertThatThrownBy(() -> admin.alterar(1, 1, new DadosUsuario(null, null, null, false, null)))
                .isInstanceOf(ConflitoException.class);
        assertThatThrownBy(() -> admin.alterar(1, 1, new DadosUsuario(null, null, Papel.USUARIO, null, null)))
                .isInstanceOf(ConflitoException.class);

        var bia = admin.criar(1, new DadosUsuario("Bia", "Bia@Exemplo.com", null, null, true));
        assertThat(bia.email()).isEqualTo("bia@exemplo.com");
        assertThat(bia.senhaHash()).isNull();
        assertThat(email.enviados.get(email.enviados.size() - 1).texto()).contains("https://app.exemplo").doesNotContainPattern("\\d{6}");
        assertThatThrownBy(() -> admin.criar(1, new DadosUsuario("Outra", "bia@exemplo.com", null, null, null)))
                .isInstanceOf(ConflitoException.class);

        var tokenDaBia = credenciais.criarToken(bia.id(), "bia", 10);
        assertThat(credenciais.autenticar(tokenDaBia.valor())).isPresent();
        admin.alterar(1, bia.id(), new DadosUsuario(null, null, null, false, null));
        assertThat(credenciais.autenticar(tokenDaBia.valor())).isEmpty();
        // sem senha definida, a Bia nao entra pelo login
        assertThatThrownBy(() -> login.entrar("bia@exemplo.com", "qualquer senha longa", null, PC))
                .isInstanceOf(AcessoNegadoException.class);
    }
}
