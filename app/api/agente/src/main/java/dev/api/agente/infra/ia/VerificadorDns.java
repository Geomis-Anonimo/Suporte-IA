package dev.api.agente.infra.ia;

import dev.api.agente.core.application.port.VerificadorDeEndereco;
import dev.api.agente.core.domain.ProvedorIA;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * Resolve o host do provedor e recusa se QUALQUER endereco for interno: loopback, rede privada (10/8, 172.16/12,
 * 192.168/16, fc00::/7), link-local (169.254/16, inclui o servico de metadados da nuvem), CGNAT (100.64/10),
 * multicast ou "qualquer". Impede usar o "provedor" para alcancar servicos da rede ou do cluster.
 */
public class VerificadorDns implements VerificadorDeEndereco {

    @Override
    public void verificar(String urlBase) {
        String host = ProvedorIA.host(urlBase);
        InetAddress[] enderecos;
        try {
            enderecos = InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            throw new IllegalArgumentException("host do provedor nao encontrado: " + host);
        }
        for (InetAddress ip : enderecos)
            if (interno(ip)) throw new IllegalArgumentException("o endereco do provedor aponta para a rede interna");
    }

    static boolean interno(InetAddress ip) {
        if (ip.isLoopbackAddress() || ip.isSiteLocalAddress() || ip.isLinkLocalAddress() || ip.isAnyLocalAddress()
                || ip.isMulticastAddress()) return true;
        byte[] b = ip.getAddress();
        if (ip instanceof Inet6Address) return (b[0] & 0xFE) == 0xFC; // fc00::/7 (ULA)
        int primeiro = b[0] & 0xFF;
        int segundo = b[1] & 0xFF;
        return primeiro == 0 || (primeiro == 100 && segundo >= 64 && segundo <= 127); // 0/8 e CGNAT 100.64/10
    }
}
