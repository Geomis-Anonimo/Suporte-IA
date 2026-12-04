package dev.api.acesso.infra.web;

import dev.api.acesso.core.application.CredencialService.Autenticado;
import dev.api.shared.core.port.UsuarioAtualPort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Usuario autenticado pelo {@link FiltroDeAutenticacao}. Sem autenticacao, falha (nunca assume um usuario). */
public class UsuarioAtualDaRequisicao implements UsuarioAtualPort {

    @Override
    public long id() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a != null && a.getPrincipal() instanceof Autenticado autenticado) return autenticado.usuarioId();
        throw new IllegalStateException("Nenhum usuario autenticado nesta requisicao");
    }
}
