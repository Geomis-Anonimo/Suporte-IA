package dev.api.acesso.infra.web;

import dev.api.acesso.core.application.CredencialService;
import dev.api.acesso.core.application.CredencialService.Autenticado;
import dev.api.acesso.core.domain.Segredos;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Porta de entrada de toda requisicao:
 * <ol>
 *   <li>token de servico (X-Servico-Token, comparado em tempo constante): prova que a chamada veio do BFF.
 *       Exigido sempre que {@code exigirServicoToken} (padrao; so o compose local desliga);</li>
 *   <li>IP do cliente: o do cabecalho X-Ip-Cliente so com o token de servico valido;</li>
 *   <li>Authorization: Bearer (sessao de login ou token pessoal) -> usuario autenticado. O usuario nunca vem de
 *       um campo da requisicao.</li>
 * </ol>
 */
public class FiltroDeAutenticacao extends OncePerRequestFilter {
    static final String CABECALHO_SERVICO = "X-Servico-Token";
    /** Autoridade de quem entrou com sessao de login (acoes criticas nao aceitam token pessoal). */
    public static final String SESSAO = "SESSAO";

    private final CredencialService credenciais;
    private final boolean exigirServicoToken;
    private final String servicoToken;

    public FiltroDeAutenticacao(CredencialService credenciais, boolean exigirServicoToken, String servicoToken) {
        this.credenciais = credenciais;
        this.exigirServicoToken = exigirServicoToken;
        this.servicoToken = servicoToken == null ? "" : servicoToken;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        boolean doServico = !servicoToken.isEmpty() && Segredos.iguais(servicoToken, req.getHeader(CABECALHO_SERVICO));
        if (exigirServicoToken && !doServico) {
            RespostasDeErro.escrever(res, HttpServletResponse.SC_UNAUTHORIZED, "Nao autorizado");
            return;
        }
        String ipInformado = req.getHeader(IpDoCliente.CABECALHO);
        req.setAttribute(IpDoCliente.ATRIBUTO,
                doServico && IpDoCliente.valido(ipInformado) ? ipInformado : req.getRemoteAddr());
        String autorizacao = req.getHeader("Authorization");
        if (autorizacao != null && autorizacao.startsWith("Bearer ")) {
            credenciais.autenticar(autorizacao.substring("Bearer ".length()).strip())
                    .ifPresent(a -> SecurityContextHolder.getContext().setAuthentication(autenticacao(a)));
        }
        try {
            chain.doFilter(req, res);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private static UsernamePasswordAuthenticationToken autenticacao(Autenticado a) {
        List<GrantedAuthority> autoridades = new ArrayList<>();
        autoridades.add(new SimpleGrantedAuthority("ROLE_" + a.papel().name()));
        if (a.viaSessao()) autoridades.add(new SimpleGrantedAuthority(SESSAO));
        return UsernamePasswordAuthenticationToken.authenticated(a, null, autoridades);
    }
}
