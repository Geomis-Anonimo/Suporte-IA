package dev.api.acesso.core.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Geracao e hash de segredos de acesso. Tokens e codigos saem de {@link SecureRandom}; no banco fica so o
 * SHA-256 (o valor existe apenas na resposta que o entrega). Nao e JWT: e um valor opaco, revogavel na hora.
 */
public final class Segredos {
    public static final String PREFIXO_TOKEN_PESSOAL = "pat_";
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private Segredos() { }

    /** 32 bytes aleatorios em base64url (43 caracteres). Sessoes, aparelhos e desafios. */
    public static String novoToken() {
        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String novoTokenPessoal() {
        return PREFIXO_TOKEN_PESSOAL + novoToken();
    }

    /** Codigo de 6 digitos (000000 a 999999). */
    public static String novoCodigo() {
        return String.format("%06d", ALEATORIO.nextInt(1_000_000));
    }

    public static String hash(String valor) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponivel", e);
        }
    }

    /** Hash do codigo ligado ao desafio: o mesmo codigo em outro desafio nao confere. */
    public static String hashDoCodigo(String desafio, String codigo) {
        return hash(desafio + ":" + codigo);
    }

    /** Comparacao em tempo constante (nao vaza, pelo tempo, quantos caracteres conferem). */
    public static boolean iguais(String a, String b) {
        if (a == null || b == null) return false;
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
