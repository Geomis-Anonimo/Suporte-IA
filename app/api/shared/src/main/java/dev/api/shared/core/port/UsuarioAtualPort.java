package dev.api.shared.core.port;

/**
 * Quem esta fazendo a requisicao. Os adaptadores de persistencia de todos os modulos filtram cada consulta por
 * {@link #id()}: o dono do dado sai sempre da sessao (ou do token pessoal), nunca de um campo da requisicao.
 * Sem usuario autenticado, {@link #id()} falha (fecha em vez de abrir).
 */
public interface UsuarioAtualPort {

    /** Id do usuario autenticado. Lanca IllegalStateException se nao houver um. */
    long id();
}
