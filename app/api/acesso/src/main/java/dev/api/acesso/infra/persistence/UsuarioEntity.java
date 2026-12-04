package dev.api.acesso.infra.persistence;

import dev.api.acesso.core.domain.Papel;
import dev.api.acesso.core.domain.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Espelho da tabela {@code usuario}. */
@Entity
@Table(name = "usuario")
class UsuarioEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String nome;
    private String email;
    @Column(name = "senha_hash")
    private String senhaHash;
    @Enumerated(EnumType.STRING)
    private Papel papel;
    private boolean ativo;
    @Column(name = "usa_chave_do_admin")
    private boolean usaChaveDoAdmin;
    @Column(name = "criado_em")
    private Instant criadoEm;
    @Column(name = "ultimo_acesso_em")
    private Instant ultimoAcessoEm;
    @Column(name = "excluido_em")
    private Instant excluidoEm;

    protected UsuarioEntity() { }

    static UsuarioEntity de(Usuario u) {
        UsuarioEntity e = new UsuarioEntity();
        e.id = u.id();
        e.nome = u.nome();
        e.email = u.email();
        e.senhaHash = u.senhaHash();
        e.papel = u.papel();
        e.ativo = u.ativo();
        e.usaChaveDoAdmin = u.usaChaveDoAdmin();
        e.criadoEm = u.criadoEm();
        e.ultimoAcessoEm = u.ultimoAcessoEm();
        e.excluidoEm = u.excluidoEm();
        return e;
    }

    Usuario paraDominio() {
        return new Usuario(id, nome, email, senhaHash, papel, ativo, usaChaveDoAdmin, criadoEm, ultimoAcessoEm, excluidoEm);
    }
}
