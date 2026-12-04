package dev.api.acesso.presentation.dto;

import dev.api.acesso.core.domain.Papel;
import dev.api.acesso.core.domain.Registros.AparelhoConfiavel;
import dev.api.acesso.core.domain.Registros.IpBloqueado;
import dev.api.acesso.core.domain.Registros.RegistroAcesso;
import dev.api.acesso.core.domain.Registros.Sessao;
import dev.api.acesso.core.domain.Registros.TokenPessoal;
import dev.api.acesso.core.domain.Usuario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Corpos das rotas /api/acesso, /api/conta e /api/admin. Nenhuma resposta traz hash, senha ou codigo. */
public final class AcessoDtos {
    private AcessoDtos() { }

    // ---- login (chamado pelo BFF)

    /** {@code aparelho}: token do aparelho confiavel (cookie do BFF); {@code pwa}: veio da PWA instalada. */
    public record LoginRequest(@NotBlank String email, @NotBlank String senha, String aparelho, boolean pwa) { }

    /** {@code resultado}: ENTROU (com sessao) ou CODIGO_ENVIADO (com desafio). */
    public record LoginResponse(String resultado, String sessao, ZonedDateTime expiraEm, String aparelho, String desafio) { }

    public record CodigoRequest(@NotBlank String desafio, @NotBlank String codigo, boolean confiarAparelho, boolean pwa) { }

    public record PrimeiroAcessoRequest(@NotBlank String email) { }

    public record PrimeiroAcessoResponse(String desafio, String mensagem) { }

    public record DefinirSenhaRequest(@NotBlank String desafio, @NotBlank String codigo, @NotBlank String novaSenha) { }

    // ---- conta

    public record ContaResponse(long id, String nome, String email, Papel papel, boolean usaChaveDoAdmin) {
        public static ContaResponse de(Usuario u) {
            return new ContaResponse(u.id(), u.nome(), u.email(), u.papel(), u.usaChaveDoAdmin());
        }
    }

    public record TrocarSenhaRequest(@NotBlank String senhaAtual, @NotBlank String novaSenha) { }

    public record ConfirmarSenhaRequest(@NotBlank String senhaAtual) { }

    public record SessaoResponse(long id, ZonedDateTime criadaEm, ZonedDateTime ultimoUsoEm, ZonedDateTime expiraEm,
                                 String ip, String userAgent) {
        public static SessaoResponse de(Sessao s, ZoneId fuso) {
            return new SessaoResponse(s.id(), zona(s.criadaEm(), fuso), zona(s.ultimoUsoEm(), fuso), zona(s.expiraEm(), fuso),
                    s.ip(), s.userAgent());
        }
    }

    public record AparelhoResponse(long id, String nome, ZonedDateTime criadoEm, ZonedDateTime expiraEm,
                                   ZonedDateTime ultimoUsoEm) {
        public static AparelhoResponse de(AparelhoConfiavel a, ZoneId fuso) {
            return new AparelhoResponse(a.id(), a.nome(), zona(a.criadoEm(), fuso), zona(a.expiraEm(), fuso),
                    zona(a.ultimoUsoEm(), fuso));
        }
    }

    public record CriarTokenRequest(@NotBlank String senhaAtual, @NotBlank String nome, @NotNull Integer dias) { }

    /** {@code token} so vem na criacao (uma unica vez). */
    public record TokenResponse(long id, String nome, String prefixo, ZonedDateTime criadoEm, ZonedDateTime expiraEm,
                                ZonedDateTime ultimoUsoEm, ZonedDateTime revogadoEm, String token) {
        public static TokenResponse de(TokenPessoal t, ZoneId fuso, String valor) {
            return new TokenResponse(t.id(), t.nome(), t.prefixo(), zona(t.criadoEm(), fuso), zona(t.expiraEm(), fuso),
                    zona(t.ultimoUsoEm(), fuso), zona(t.revogadoEm(), fuso), valor);
        }
    }

    // ---- admin

    public record UsuarioRequest(String nome, String email, Papel papel, Boolean ativo, Boolean usaChaveDoAdmin) { }

    public record UsuarioResponse(long id, String nome, String email, Papel papel, boolean ativo, boolean usaChaveDoAdmin,
                                  boolean senhaDefinida, ZonedDateTime criadoEm, ZonedDateTime ultimoAcessoEm,
                                  ZonedDateTime excluidoEm) {
        public static UsuarioResponse de(Usuario u, ZoneId fuso) {
            return new UsuarioResponse(u.id(), u.nome(), u.email(), u.papel(), u.ativo(), u.usaChaveDoAdmin(),
                    u.senhaHash() != null, zona(u.criadoEm(), fuso), zona(u.ultimoAcessoEm(), fuso), zona(u.excluidoEm(), fuso));
        }
    }

    public record RegistroResponse(String evento, String ip, String detalhe, ZonedDateTime quando) {
        public static RegistroResponse de(RegistroAcesso r, ZoneId fuso) {
            return new RegistroResponse(r.evento().name(), r.ip(), r.detalhe(), zona(r.quando(), fuso));
        }
    }

    public record BloquearIpRequest(@NotBlank String ip, String motivo) { }

    public record IpBloqueadoResponse(String ip, String motivo, ZonedDateTime bloqueadoEm, Long bloqueadoPor) {
        public static IpBloqueadoResponse de(IpBloqueado b, ZoneId fuso) {
            return new IpBloqueadoResponse(b.ip(), b.motivo(), zona(b.bloqueadoEm(), fuso), b.bloqueadoPor());
        }
    }

    public static ZonedDateTime zona(Instant i, ZoneId fuso) {
        return i == null ? null : i.atZone(fuso);
    }
}
