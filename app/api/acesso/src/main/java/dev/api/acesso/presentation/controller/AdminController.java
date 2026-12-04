package dev.api.acesso.presentation.controller;

import dev.api.acesso.core.application.AdminService;
import dev.api.acesso.core.application.AdminService.DadosUsuario;
import dev.api.acesso.presentation.dto.AcessoDtos.BloquearIpRequest;
import dev.api.acesso.presentation.dto.AcessoDtos.IpBloqueadoResponse;
import dev.api.acesso.presentation.dto.AcessoDtos.RegistroResponse;
import dev.api.acesso.presentation.dto.AcessoDtos.UsuarioRequest;
import dev.api.acesso.presentation.dto.AcessoDtos.UsuarioResponse;
import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.port.UsuarioAtualPort;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Administracao de contas e IPs bloqueados. So ADMIN com sessao de login (SegurancaConfig). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService admin;
    private final UsuarioAtualPort usuario;
    private final RelogioPort relogio;

    public AdminController(AdminService admin, UsuarioAtualPort usuario, RelogioPort relogio) {
        this.admin = admin;
        this.usuario = usuario;
        this.relogio = relogio;
    }

    @GetMapping("/usuarios")
    public List<UsuarioResponse> usuarios() {
        return admin.listar().stream().map(u -> UsuarioResponse.de(u, relogio.fuso())).toList();
    }

    /** Cria sem senha e manda o e-mail de boas-vindas; a pessoa define a senha no primeiro acesso. */
    @PostMapping("/usuarios")
    public ResponseEntity<UsuarioResponse> criar(@Valid @RequestBody UsuarioRequest r) {
        var novo = admin.criar(usuario.id(), dados(r));
        return ResponseEntity.created(URI.create("/api/admin/usuarios/" + novo.id())).body(UsuarioResponse.de(novo, relogio.fuso()));
    }

    /** Campos nulos ficam como estao. O e-mail nao muda (e a identidade da conta). */
    @PutMapping("/usuarios/{id}")
    public UsuarioResponse alterar(@PathVariable long id, @Valid @RequestBody UsuarioRequest r) {
        return UsuarioResponse.de(admin.alterar(usuario.id(), id, dados(r)), relogio.fuso());
    }

    @PostMapping("/usuarios/{id}/zerar-escada")
    public ResponseEntity<Void> zerarEscada(@PathVariable long id) {
        admin.zerarEscada(usuario.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/usuarios/{id}/encerrar-sessoes")
    public ResponseEntity<Void> encerrarSessoes(@PathVariable long id) {
        admin.encerrarSessoes(usuario.id(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/usuarios/{id}/log")
    public List<RegistroResponse> log(@PathVariable long id, @RequestParam(defaultValue = "100") int limite) {
        return admin.log(id, limite).stream().map(r -> RegistroResponse.de(r, relogio.fuso())).toList();
    }

    @GetMapping("/ips-bloqueados")
    public List<IpBloqueadoResponse> ips() {
        return admin.ipsBloqueados().stream().map(b -> IpBloqueadoResponse.de(b, relogio.fuso())).toList();
    }

    @PostMapping("/ips-bloqueados")
    public ResponseEntity<Void> bloquear(@Valid @RequestBody BloquearIpRequest r) {
        admin.bloquearIp(usuario.id(), r.ip(), r.motivo());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/ips-bloqueados/{ip}")
    public ResponseEntity<Void> liberar(@PathVariable String ip) {
        admin.liberarIp(usuario.id(), ip);
        return ResponseEntity.noContent().build();
    }

    private static DadosUsuario dados(UsuarioRequest r) {
        return new DadosUsuario(r.nome(), r.email(), r.papel(), r.ativo(), r.usaChaveDoAdmin());
    }
}
