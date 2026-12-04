package dev.api.docs.core.domain;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

/**
 * Tipos de anexo aceitos. A extensao decide o tipo, e o conteudo precisa conferir (assinatura do arquivo ou
 * texto UTF-8 valido): um executavel renomeado para .pdf e recusado.
 */
public enum TipoAnexo {
    PDF("pdf", "application/pdf", new byte[]{'%', 'P', 'D', 'F', '-'}),
    PNG("png", "image/png", new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}),
    JPG("jpg", "image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
    JPEG("jpeg", "image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
    HTML("html", "text/html; charset=utf-8", null),
    TXT("txt", "text/plain; charset=utf-8", null),
    JSON("json", "application/json", null);

    private final String extensao;
    private final String tipoConteudo;
    /** Primeiros bytes esperados; nulo = tipo de texto (UTF-8 valido, sem byte zero). */
    private final byte[] assinatura;

    TipoAnexo(String extensao, String tipoConteudo, byte[] assinatura) {
        this.extensao = extensao;
        this.tipoConteudo = tipoConteudo;
        this.assinatura = assinatura;
    }

    public String tipoConteudo() {
        return tipoConteudo;
    }

    public boolean ehTexto() {
        return assinatura == null;
    }

    public static TipoAnexo daExtensao(String nome) {
        int ponto = nome.lastIndexOf('.');
        String ext = ponto < 0 ? "" : nome.substring(ponto + 1).toLowerCase(Locale.ROOT);
        return Arrays.stream(values()).filter(t -> t.extensao.equals(ext)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("tipo de anexo nao aceito: ." + ext
                        + " (aceitos: pdf, png, jpg, jpeg, html, txt, json)"));
    }

    public boolean conteudoConfere(byte[] dados) {
        if (dados == null || dados.length == 0) return false;
        if (ehTexto()) return textoUtf8(dados);
        return dados.length >= assinatura.length
                && Arrays.equals(Arrays.copyOf(dados, assinatura.length), assinatura);
    }

    private static boolean textoUtf8(byte[] dados) {
        for (byte b : dados) if (b == 0) return false;
        try {
            StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(dados));
            return true;
        } catch (CharacterCodingException e) {
            return false;
        }
    }
}
