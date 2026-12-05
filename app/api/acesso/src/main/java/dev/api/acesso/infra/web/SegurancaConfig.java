package dev.api.acesso.infra.web;

import dev.api.acesso.core.application.CredencialService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Regras de acesso da api inteira. Sem estado no servidor (cada requisicao traz o Bearer), sem CSRF (nao ha
 * cookie de sessao na api; o cookie fica no BFF), sem formulario nem Basic.
 * <ul>
 *   <li>publico: so os passos do login e do primeiro acesso, e os webhooks internos em /api/entrada/** (cada um
 *       confere o proprio segredo);</li>
 *   <li>/api/admin/**: ADMIN com sessao de login (token pessoal nao vale);</li>
 *   <li>trocar senha, criar token pessoal e excluir a conta: so com sessao de login;</li>
 *   <li>o resto: qualquer usuario autenticado (sessao ou token pessoal).</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SegurancaConfig {

    @Bean
    SecurityFilterChain seguranca(HttpSecurity http, CredencialService credenciais,
                                  @Value("${acesso.exigir-servico-token:true}") boolean exigirServicoToken,
                                  @Value("${acesso.servico-token:}") String servicoToken) throws Exception {
        if (exigirServicoToken && servicoToken.length() < 32)
            throw new IllegalStateException("SERVICO_TOKEN ausente ou curto (minimo 32 caracteres): defina-o, "
                    + "ou desligue ACESSO_EXIGIR_SERVICO_TOKEN apenas no ambiente local");
        var filtro = new FiltroDeAutenticacao(credenciais, exigirServicoToken, servicoToken);
        AuthorizationManager<RequestAuthorizationContext> adminComSessao = AuthorizationManagers.allOf(
                AuthorityAuthorizationManager.<RequestAuthorizationContext>hasRole("ADMIN"),
                AuthorityAuthorizationManager.<RequestAuthorizationContext>hasAuthority(FiltroDeAutenticacao.SESSAO));
        return http
                .csrf(c -> c.disable())
                .httpBasic(b -> b.disable())
                .formLogin(f -> f.disable())
                .logout(l -> l.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(filtro, UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.POST, "/api/acesso/login", "/api/acesso/codigo",
                                "/api/acesso/primeiro-acesso", "/api/acesso/definir-senha").permitAll()
                        .requestMatchers("/error").permitAll()
                        // webhooks internos: a propria rota confere o segredo dela (ver FiltroDeAutenticacao)
                        .requestMatchers(HttpMethod.POST, FiltroDeAutenticacao.ENTRADA + "**").permitAll()
                        .requestMatchers("/api/admin/**").access(adminComSessao)
                        .requestMatchers(HttpMethod.PUT, "/api/conta/senha").hasAuthority(FiltroDeAutenticacao.SESSAO)
                        .requestMatchers(HttpMethod.POST, "/api/conta/tokens").hasAuthority(FiltroDeAutenticacao.SESSAO)
                        .requestMatchers(HttpMethod.DELETE, "/api/conta").hasAuthority(FiltroDeAutenticacao.SESSAO)
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) ->
                                RespostasDeErro.escrever(res, HttpServletResponse.SC_UNAUTHORIZED, "Nao autenticado"))
                        .accessDeniedHandler((req, res, ex) ->
                                RespostasDeErro.escrever(res, HttpServletResponse.SC_FORBIDDEN, "Sem permissao")))
                .build();
    }
}
