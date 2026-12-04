package dev.api.acesso.presentation.controller;

import dev.api.acesso.core.application.ContaService;
import dev.api.acesso.core.application.CredencialService;
import dev.api.acesso.core.application.SenhaService;
import dev.api.acesso.infra.web.IpDoCliente;
import dev.api.acesso.presentation.dto.AcessoDtos.AparelhoResponse;
import dev.api.acesso.presentation.dto.AcessoDtos.ConfirmarSenhaRequest;
import dev.api.acesso.presentation.dto.AcessoDtos.ContaResponse;
import dev.api.acesso.presentation.dto.AcessoDtos.CriarTokenRequest;
import dev.api.acesso.presentation.dto.AcessoDtos.SessaoResponse;
import dev.api.acesso.presentation.dto.AcessoDtos.TokenResponse;
import dev.api.acesso.presentation.dto.AcessoDtos.TrocarSenhaRequest;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.port.UsuarioAtualPort;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A propria conta. Trocar senha, criar token pessoal e excluir a conta exigem sessao de login (nao token
 * pessoal) e a senha atual. Tudo e sempre da conta do Bearer: nenhum id de usuario vem da requisicao.
 */
@RestController
@RequestMapping("/api/conta")
public class ContaController {
    private final ContaService contas;
    private final SenhaService senhas;
    private final CredencialService credenciais;
    private final UsuarioAtualPort usuario;
    private final RelogioPort relogio;

    public ContaController(ContaService contas, SenhaService senhas, CredencialService credenciais, UsuarioAtualPort usuario,
                           RelogioPort relogio) {
        this.contas = contas;
        this.senhas = senhas;
        this.credenciais = credenciais;
        this.usuario = usuario;
        this.relogio = relogio;
    }

    @GetMapping
    public ContaResponse dados() {
        return ContaResponse.de(contas.dados(usuario.id()));
    }

    /** Encerra todas as sessoes (inclusive esta), aparelhos confiaveis e tokens pessoais. */
    @PutMapping("/senha")
    public ResponseEntity<Void> trocarSenha(@Valid @RequestBody TrocarSenhaRequest r, HttpServletRequest req) {
        senhas.trocar(usuario.id(), r.senhaAtual(), r.novaSenha(), IpDoCliente.de(req));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/sessoes")
    public List<SessaoResponse> sessoes() {
        return credenciais.sessoes(usuario.id()).stream().map(s -> SessaoResponse.de(s, relogio.fuso())).toList();
    }

    @DeleteMapping("/sessoes/{id}")
    public ResponseEntity<Void> encerrarSessao(@PathVariable long id) {
        if (!credenciais.encerrarSessao(id, usuario.id())) throw new RecursoNaoEncontradoException("Sessao nao encontrada");
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/aparelhos")
    public List<AparelhoResponse> aparelhos() {
        return credenciais.aparelhos(usuario.id()).stream().map(a -> AparelhoResponse.de(a, relogio.fuso())).toList();
    }

    @DeleteMapping("/aparelhos/{id}")
    public ResponseEntity<Void> esquecerAparelho(@PathVariable long id) {
        if (!credenciais.esquecerAparelho(id, usuario.id())) throw new RecursoNaoEncontradoException("Aparelho nao encontrado");
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/tokens")
    public List<TokenResponse> tokens() {
        return credenciais.tokens(usuario.id()).stream().map(t -> TokenResponse.de(t, relogio.fuso(), null)).toList();
    }

    /** O valor do token vem so nesta resposta: guarde na hora. */
    @PostMapping("/tokens")
    public ResponseEntity<TokenResponse> criarToken(@Valid @RequestBody CriarTokenRequest r, HttpServletRequest req) {
        var criado = contas.criarToken(usuario.id(), r.senhaAtual(), r.nome(), r.dias(), IpDoCliente.de(req));
        return ResponseEntity.status(HttpStatus.CREATED).body(TokenResponse.de(criado.token(), relogio.fuso(), criado.valor()));
    }

    @DeleteMapping("/tokens/{id}")
    public ResponseEntity<Void> revogarToken(@PathVariable long id, HttpServletRequest req) {
        contas.revogarToken(usuario.id(), id, IpDoCliente.de(req));
        return ResponseEntity.noContent().build();
    }

    /** Exclusao logica (LGPD): a conta para de entrar; os dados ficam guardados. */
    @DeleteMapping
    public ResponseEntity<Void> excluir(@Valid @RequestBody ConfirmarSenhaRequest r, HttpServletRequest req) {
        contas.excluir(usuario.id(), r.senhaAtual(), IpDoCliente.de(req));
        return ResponseEntity.noContent().build();
    }
}
