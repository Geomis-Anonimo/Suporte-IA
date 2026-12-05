package dev.api.shared.core.seguranca;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Acha segredos de formato inconfundivel (tokens e chaves com prefixo conhecido, chave privada, URL de webhook)
 * num texto. So padroes de alta confianca, para nao recusar texto legitimo. Nunca devolve o valor encontrado,
 * so o tipo e a linha. Sem estado: pode ser compartilhado.
 */
public final class DetectorDeSegredos {

    /** Onde o segredo apareceu. {@code linha} comeca em 1. */
    public record Achado(String tipo, int linha) { }

    /** Posicao exata de um segredo no texto ({@code fim} exclusivo), para mascarar so aquele trecho. */
    public record Trecho(int inicio, int fim, String tipo) { }

    /** Todos os trechos com segredo, em ordem de inicio (usado pelo proxy de saida para trocar por marcadores). */
    public List<Trecho> localizar(String texto) {
        List<Trecho> trechos = new ArrayList<>();
        if (texto == null || texto.isEmpty()) return trechos;
        for (Map.Entry<String, Pattern> padrao : PADROES.entrySet()) {
            var m = padrao.getValue().matcher(texto);
            while (m.find()) trechos.add(new Trecho(m.start(), m.end(), padrao.getKey()));
        }
        trechos.sort(java.util.Comparator.comparingInt(Trecho::inicio));
        return trechos;
    }

    private static final Map<String, Pattern> PADROES = new LinkedHashMap<>();

    static {
        PADROES.put("CHAVE_PRIVADA", Pattern.compile("-----BEGIN [A-Z ]*PRIVATE KEY-----"));
        PADROES.put("TOKEN_GITHUB", Pattern.compile("\\b(?:gh[pousr]_[A-Za-z0-9]{36,}|github_pat_[A-Za-z0-9_]{40,})"));
        PADROES.put("CHAVE_API", Pattern.compile("\\bsk-[A-Za-z0-9_-]{32,}"));
        PADROES.put("CHAVE_AWS", Pattern.compile("\\bAKIA[0-9A-Z]{16}\\b"));
        PADROES.put("TOKEN_SLACK", Pattern.compile("\\bxox[abprs]-[A-Za-z0-9-]{10,}"));
        PADROES.put("WEBHOOK_DISCORD",
                Pattern.compile("discord(?:app)?\\.com/api/webhooks/\\d+/[A-Za-z0-9_-]{20,}", Pattern.CASE_INSENSITIVE));
        // token de bot: id do bot em base64, timestamp e HMAC, separados por ponto
        PADROES.put("TOKEN_DISCORD", Pattern.compile("\\b[MNO][A-Za-z0-9_-]{23,27}\\.[A-Za-z0-9_-]{6}\\.[A-Za-z0-9_-]{27,40}\\b"));
        PADROES.put("JWT", Pattern.compile("\\beyJ[A-Za-z0-9_-]{10,}\\.eyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}"));
    }

    public List<Achado> detectar(String texto) {
        List<Achado> achados = new ArrayList<>();
        if (texto == null || texto.isEmpty()) return achados;
        String[] linhas = texto.split("\n", -1);
        for (int i = 0; i < linhas.length; i++) {
            for (Map.Entry<String, Pattern> padrao : PADROES.entrySet()) {
                if (padrao.getValue().matcher(linhas[i]).find()) achados.add(new Achado(padrao.getKey(), i + 1));
            }
        }
        return achados;
    }

    /** Texto para mensagem de erro: tipos e linhas, nunca os valores. Ex.: "TOKEN_GITHUB na linha 3". */
    public static String descrever(List<Achado> achados) {
        return String.join(", ", achados.stream().map(a -> a.tipo() + " na linha " + a.linha()).toList());
    }
}
