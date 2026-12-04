package dev.api.agente.infra.ia;

import dev.api.agente.core.application.port.CifraPort;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-256-GCM com IV aleatorio de 12 bytes por gravacao (guardado na frente do texto cifrado) e o contexto
 * (ex.: "usuario:1") como dado autenticado. A chave mestra vem de AGENTE_CHAVE_MESTRA (32 bytes em base64),
 * nunca do banco. Sem ela, {@link #disponivel()} e falso e qualquer uso lanca CifraIndisponivelException.
 */
public class CifraAesGcm implements CifraPort {
    private static final int TAMANHO_IV = 12;
    private static final int TAMANHO_TAG_BITS = 128;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final SecretKey chave;

    public CifraAesGcm(String chaveMestraBase64) {
        this.chave = lerChave(chaveMestraBase64);
    }

    @Override
    public boolean disponivel() {
        return chave != null;
    }

    @Override
    public byte[] cifrar(String texto, String contexto) {
        exigirChave();
        try {
            byte[] iv = new byte[TAMANHO_IV];
            ALEATORIO.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, chave, new GCMParameterSpec(TAMANHO_TAG_BITS, iv));
            c.updateAAD(contexto.getBytes(StandardCharsets.UTF_8));
            byte[] cifrado = c.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            return ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao cifrar", e);
        }
    }

    @Override
    public String decifrar(byte[] dados, String contexto) {
        exigirChave();
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, chave, new GCMParameterSpec(TAMANHO_TAG_BITS, dados, 0, TAMANHO_IV));
            c.updateAAD(contexto.getBytes(StandardCharsets.UTF_8));
            return new String(c.doFinal(dados, TAMANHO_IV, dados.length - TAMANHO_IV), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            // chave mestra trocada, dado adulterado ou de outro usuario: nunca devolve lixo
            throw new IllegalStateException("Nao foi possivel decifrar a credencial (chave mestra trocada?)");
        }
    }

    private void exigirChave() {
        if (chave == null) throw new CifraIndisponivelException();
    }

    private static SecretKey lerChave(String base64) {
        if (base64 == null || base64.isBlank()) return null;
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64.strip());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("AGENTE_CHAVE_MESTRA nao e base64 valido");
        }
        if (bytes.length != 32) throw new IllegalStateException("AGENTE_CHAVE_MESTRA precisa ter 32 bytes (256 bits)");
        return new SecretKeySpec(bytes, "AES");
    }
}
