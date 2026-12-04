package dev.api.acesso.infra.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.regex.Pattern;

/**
 * IP de quem fez a requisicao. O cabecalho X-Ip-Cliente so e aceito quando veio do BFF com o token de servico
 * valido (o filtro decide); em qualquer outro caso vale o IP da conexao. Assim ninguem forja o IP para fugir
 * da escada de espera.
 */
public final class IpDoCliente {
    static final String ATRIBUTO = IpDoCliente.class.getName();
    static final String CABECALHO = "X-Ip-Cliente";
    private static final Pattern FORMATO = Pattern.compile("[0-9A-Fa-f:.]{2,45}");

    private IpDoCliente() { }

    public static String de(HttpServletRequest requisicao) {
        Object ip = requisicao.getAttribute(ATRIBUTO);
        return ip == null ? requisicao.getRemoteAddr() : ip.toString();
    }

    static boolean valido(String ip) {
        return ip != null && FORMATO.matcher(ip).matches();
    }
}
