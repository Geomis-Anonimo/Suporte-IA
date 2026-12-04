package dev.api.docs.core.domain;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * Caminho de uma nota, no padrao da antiga pasta docs/ (ex.: {@code guardian/projects/x/reunioes/2026-11-20-y.md}).
 * Valida o formato e deduz tipo, squad, projeto e data, para ninguem precisar preencher a mao:
 * <pre>
 *   &lt;time&gt;/dailies/AAAA-MM-DD-*.md                   DAILY
 *   &lt;time&gt;/projects/&lt;p&gt;/README.md                    README
 *   &lt;time&gt;/projects/&lt;p&gt;/.../reunioes/AAAA-MM-DD-*.md  ATA
 *   .../fluxo-*.md                                     FLUXO
 *   &lt;time&gt;/alinhamento/...                            ALINHAMENTO
 *   qualquer outro                                     NOTA
 * </pre>
 *
 * @param squad   1a pasta (nulo para arquivos na raiz)
 * @param projeto pasta logo depois de {@code projects/} (nulo fora de projeto)
 * @param data    prefixo AAAA-MM-DD do nome do arquivo, se houver e for uma data valida
 */
public record Caminho(String valor, TipoDocumento tipo, String squad, String projeto, LocalDate data) {

    public static final int MAX = 300;
    private static final Pattern PERMITIDO = Pattern.compile("[A-Za-z0-9._/-]+");
    private static final Pattern PREFIXO_DATA = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}.*");

    public static Caminho de(String bruto) {
        if (bruto == null || bruto.isBlank()) throw new IllegalArgumentException("caminho e obrigatorio");
        String valor = bruto.strip();
        if (valor.length() > MAX) throw new IllegalArgumentException("caminho passa de " + MAX + " caracteres");
        if (!PERMITIDO.matcher(valor).matches())
            throw new IllegalArgumentException("caminho so aceita letras, numeros, '.', '_', '-' e '/'");
        if (!valor.endsWith(".md")) throw new IllegalArgumentException("caminho deve terminar em .md");
        String[] partes = valor.split("/", -1);
        // bloqueia "/" no inicio ou no fim, "//", "." e ".." (nada de sair da estrutura)
        if (Arrays.stream(partes).anyMatch(p -> p.isEmpty() || p.startsWith(".")))
            throw new IllegalArgumentException("caminho invalido: sem '/' no inicio, '//' ou partes iniciadas por '.'");

        String arquivo = partes[partes.length - 1];
        String squad = partes.length > 1 ? partes[0] : null;
        String projeto = partes.length > 3 && partes[1].equals("projects") ? partes[2] : null;
        LocalDate data = dataDoNome(arquivo);
        return new Caminho(valor, tipo(partes, arquivo, projeto, data), squad, projeto, data);
    }

    /** Pasta onde ficam os anexos da nota: a do projeto, se houver; senao, a pasta da propria nota. */
    public String pastaDeAnexos() {
        if (projeto != null) return squad + "/projects/" + projeto + "/anexos";
        int barra = valor.lastIndexOf('/');
        return (barra < 0 ? "" : valor.substring(0, barra + 1)) + "anexos";
    }

    /** Nome do arquivo sem a extensao .md (titulo de reserva quando a nota nao tem "# titulo"). */
    public String nomeSemExtensao() {
        String arquivo = valor.substring(valor.lastIndexOf('/') + 1);
        return arquivo.substring(0, arquivo.length() - ".md".length());
    }

    private static TipoDocumento tipo(String[] partes, String arquivo, String projeto, LocalDate data) {
        if (arquivo.startsWith("fluxo-")) return TipoDocumento.FLUXO;
        if (projeto != null && partes.length == 4 && arquivo.equals("README.md")) return TipoDocumento.README;
        boolean emReunioes = Arrays.asList(partes).subList(0, partes.length - 1).contains("reunioes");
        if (emReunioes && data != null) return TipoDocumento.ATA;
        if (partes.length >= 3 && partes[1].equals("dailies") && data != null) return TipoDocumento.DAILY;
        if (partes.length >= 3 && partes[1].equals("alinhamento")) return TipoDocumento.ALINHAMENTO;
        return TipoDocumento.NOTA;
    }

    private static LocalDate dataDoNome(String arquivo) {
        if (!PREFIXO_DATA.matcher(arquivo).matches()) return null;
        try {
            return LocalDate.parse(arquivo.substring(0, 10));
        } catch (DateTimeException e) {
            return null;
        }
    }
}
