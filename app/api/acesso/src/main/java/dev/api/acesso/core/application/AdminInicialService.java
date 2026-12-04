package dev.api.acesso.core.application;

import dev.api.acesso.core.application.port.UsuarioRepository;
import dev.api.acesso.core.domain.Papel;
import dev.api.acesso.core.domain.Usuario;
import dev.api.shared.core.port.RelogioPort;

/**
 * Na primeira subida (nenhuma conta), cria o ADMIN inicial com id 1, sem senha: ele a define no primeiro acesso,
 * por codigo no e-mail. Os dados que ja existiam antes do login (migracao) pertencem ao id 1.
 */
public class AdminInicialService {
    public static final long ID_DO_ADMIN_INICIAL = 1;

    private final UsuarioRepository usuarios;
    private final RelogioPort relogio;

    public AdminInicialService(UsuarioRepository usuarios, RelogioPort relogio) {
        this.usuarios = usuarios;
        this.relogio = relogio;
    }

    /** @return true se criou agora */
    public boolean garantir(String email, String nome) {
        if (usuarios.existeAlgum()) return false;
        if (email == null || email.isBlank() || nome == null || nome.isBlank())
            throw new IllegalStateException("Nenhuma conta cadastrada: defina ACESSO_EMAIL_INICIAL e ACESSO_NOME_INICIAL");
        usuarios.inserirComId(ID_DO_ADMIN_INICIAL,
                new Usuario(null, nome, email, null, Papel.ADMIN, true, false, relogio.agora(), null, null));
        return true;
    }
}
