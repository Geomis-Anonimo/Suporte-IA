package dev.api.acesso.presentation.controller;

import dev.api.acesso.core.application.LoginService;
import dev.api.acesso.core.application.LoginService.CodigoEnviado;
import dev.api.acesso.core.application.LoginService.Entrou;
import dev.api.acesso.core.application.LoginService.Origem;
import dev.api.acesso.core.application.SenhaService;
import dev.api.acesso.infra.web.IpDoCliente;
import dev.api.acesso.presentation.dto.AcessoDtos;
import dev.api.acesso.presentation.dto.AcessoDtos.CodigoRequest;
import dev.api.acesso.presentation.dto.AcessoDtos.DefinirSenhaRequest;
import dev.api.acesso.presentation.dto.AcessoDtos.LoginRequest;
import dev.api.acesso.presentation.dto.AcessoDtos.LoginResponse;
import dev.api.acesso.presentation.dto.AcessoDtos.PrimeiroAcessoRequest;
import dev.api.acesso.presentation.dto.AcessoDtos.PrimeiroAcessoResponse;
import dev.api.shared.core.port.RelogioPort;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Login e primeiro acesso. Rotas publicas (mas, em producao, so alcancaveis pelo BFF com o token de servico).
 * Falhas respondem sempre a mesma mensagem generica (401).
 */
@RestController
@RequestMapping("/api/acesso")
public class AcessoController {
    private final LoginService login;
    private final SenhaService senhas;
    private final RelogioPort relogio;

    public AcessoController(LoginService login, SenhaService senhas, RelogioPort relogio) {
        this.login = login;
        this.senhas = senhas;
        this.relogio = relogio;
    }

    @PostMapping("/login")
    public LoginResponse entrar(@Valid @RequestBody LoginRequest r, HttpServletRequest req) {
        LoginService.Resultado resultado = login.entrar(r.email(), r.senha(), r.aparelho(), origem(req, r.pwa()));
        if (resultado instanceof CodigoEnviado c) return new LoginResponse("CODIGO_ENVIADO", null, null, null, c.desafio());
        return entrou((Entrou) resultado);
    }

    @PostMapping("/codigo")
    public LoginResponse confirmarCodigo(@Valid @RequestBody CodigoRequest r, HttpServletRequest req) {
        return entrou(login.confirmarCodigo(r.desafio(), r.codigo(), r.confiarAparelho(), origem(req, r.pwa())));
    }

    /** Sempre a mesma resposta, exista ou nao o e-mail. */
    @PostMapping("/primeiro-acesso")
    public ResponseEntity<PrimeiroAcessoResponse> primeiroAcesso(@Valid @RequestBody PrimeiroAcessoRequest r,
                                                                 HttpServletRequest req) {
        String desafio = senhas.pedirCodigo(r.email(), IpDoCliente.de(req));
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(new PrimeiroAcessoResponse(desafio, "Se o e-mail estiver cadastrado, enviamos um codigo."));
    }

    @PostMapping("/definir-senha")
    public ResponseEntity<Void> definirSenha(@Valid @RequestBody DefinirSenhaRequest r, HttpServletRequest req) {
        senhas.definirComCodigo(r.desafio(), r.codigo(), r.novaSenha(), IpDoCliente.de(req));
        return ResponseEntity.noContent().build();
    }

    /** Encerra a sessao do Bearer atual. */
    @PostMapping("/sair")
    public ResponseEntity<Void> sair(@RequestHeader("Authorization") String autorizacao) {
        login.sair(autorizacao.substring("Bearer ".length()).strip());
        return ResponseEntity.noContent().build();
    }

    private LoginResponse entrou(Entrou e) {
        return new LoginResponse("ENTROU", e.sessao(), AcessoDtos.zona(e.expiraEm(), relogio.fuso()), e.aparelho(), null);
    }

    private static Origem origem(HttpServletRequest req, boolean pwa) {
        return new Origem(IpDoCliente.de(req), req.getHeader("User-Agent"), pwa);
    }
}
