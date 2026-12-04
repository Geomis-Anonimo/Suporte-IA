package dev.api.agente.core.domain;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.Locale;

/**
 * Provedor de IA de um usuario. A chave fica cifrada no banco e nunca sai daqui: so {@code chaveFinal} (4 ultimos
 * caracteres) aparece. O endereco e validado aqui (formato) e na infra (o host nao pode apontar para a rede interna).
 *
 * @param limiteChamadasDia controle de uso do PERSONALIZADO (nulo = sem limite)
 */
public record ProvedorIA(Long id, TipoProvedor tipo, String nome, String urlBase, String modelo, String chaveFinal,
                         Integer limiteChamadasDia, Instant ultimoTesteEm, Boolean ultimoTesteOk, Instant criadoEm,
                         Instant atualizadoEm) {

    public ProvedorIA {
        if (tipo == null) throw new IllegalArgumentException("tipo e obrigatorio");
        if (nome == null || nome.isBlank() || nome.strip().length() > 60)
            throw new IllegalArgumentException("nome e obrigatorio (ate 60 caracteres)");
        nome = nome.strip();
        urlBase = tipo == TipoProvedor.OPENROUTER ? TipoProvedor.URL_OPENROUTER : validarUrl(urlBase);
        modelo = modelo == null || modelo.isBlank() ? null : modelo.strip();
        if (modelo != null && (modelo.length() > 200 || modelo.chars().anyMatch(Character::isWhitespace)))
            throw new IllegalArgumentException("modelo invalido (sem espacos, ate 200 caracteres)");
        if (limiteChamadasDia != null && limiteChamadasDia < 1)
            throw new IllegalArgumentException("limiteChamadasDia deve ser positivo");
    }

    public boolean temChave() {
        return chaveFinal != null;
    }

    /**
     * Endereco do personalizado: https, com host, sem usuario/senha, sem query nem fragmento, ate 300 caracteres.
     * A barra final e tirada. Se o host aponta para a rede interna e conferido na infra (DNS), ao salvar e a cada chamada.
     */
    static String validarUrl(String bruto) {
        if (bruto == null || bruto.isBlank()) throw new IllegalArgumentException("urlBase e obrigatoria");
        String url = bruto.strip();
        if (url.length() > 300) throw new IllegalArgumentException("urlBase passa de 300 caracteres");
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("urlBase invalida");
        }
        if (!"https".equals(uri.getScheme() == null ? null : uri.getScheme().toLowerCase(Locale.ROOT)))
            throw new IllegalArgumentException("urlBase precisa ser https");
        if (uri.getHost() == null || uri.getHost().isBlank()) throw new IllegalArgumentException("urlBase sem host");
        if (uri.getRawUserInfo() != null) throw new IllegalArgumentException("urlBase nao pode ter usuario/senha");
        if (uri.getRawQuery() != null || uri.getRawFragment() != null)
            throw new IllegalArgumentException("urlBase nao pode ter query nem fragmento");
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    public static String host(String urlBase) {
        return URI.create(urlBase).getHost();
    }
}
