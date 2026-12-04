package dev.api.acesso.infra.config;

import dev.api.acesso.core.application.CredencialService;
import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.Usuario;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

/**
 * Comando de linha (perfil {@code criar-token}) que cria um token pessoal para uma conta e imprime o valor uma
 * unica vez, numa linha "TOKEN_PESSOAL=...". Serve para dar acesso ao Claude Code (script
 * app/api/scripts/criar-token.sh, que grava no .env sem exibir). Exige acesso ao banco, o que ja e privilegiado.
 */
public class CriarTokenRunner implements ApplicationRunner {
    private final UsuarioRepository usuarios;
    private final CredencialService credenciais;
    private final String email;
    private final String nome;
    private final int dias;

    public CriarTokenRunner(UsuarioRepository usuarios, CredencialService credenciais, String email, String nome, int dias) {
        this.usuarios = usuarios;
        this.credenciais = credenciais;
        this.email = email;
        this.nome = nome;
        this.dias = dias;
    }

    @Override
    public void run(ApplicationArguments args) {
        Usuario usuario = usuarios.buscarPorEmail(Usuario.normalizarEmail(email))
                .filter(u -> u.ativo() && u.excluidoEm() == null)
                .orElseThrow(() -> new IllegalStateException("Conta ativa nao encontrada para o e-mail informado"));
        CredencialService.TokenCriado criado = credenciais.criarToken(usuario.id(), nome, dias);
        System.out.println("TOKEN_PESSOAL=" + criado.valor());
    }
}
