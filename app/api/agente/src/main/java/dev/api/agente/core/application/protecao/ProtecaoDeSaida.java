package dev.api.agente.core.application.protecao;

import dev.api.shared.core.seguranca.DetectorDeSegredos;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Proxy de saida (§8.1 da spec do Geomis): troca segredos por marcadores {@code [[SEGREDO_<TIPO>_<n>]]} antes de
 * qualquer texto ir para o modelo, e restaura depois so os marcadores que ele mesmo emitiu. Deterministico e sem IA.
 * <ul>
 *   <li>o mesmo valor recebe sempre o mesmo marcador; a numeracao segue a ordem em que o valor aparece (o mesmo
 *       historico gera os mesmos marcadores em toda requisicao);</li>
 *   <li>texto de entrada que ja traga algo como {@code [[SEGREDO_} e neutralizado (ninguem forja um marcador para
 *       fazer a restauracao vazar um segredo);</li>
 *   <li>em trechos sobrepostos, vence o mais longo; no empate, o detector de maior prioridade.</li>
 * </ul>
 * Sem estado: o mapa marcador -> valor vive so durante a requisicao (no {@link Mascarado}), nunca vai para o banco.
 */
public final class ProtecaoDeSaida {

    /** Textos mascarados, o mapa para restaurar e quantas ocorrencias de cada tipo foram mascaradas. */
    public record Mascarado(List<String> textos, Map<String, String> marcadores, Map<String, Integer> porTipo) {
        public int total() {
            return porTipo.values().stream().mapToInt(Integer::intValue).sum();
        }
    }

    record Ocorrencia(int inicio, int fim, String tipo, int prioridade) {
        int tamanho() { return fim - inicio; }

        boolean cruza(Ocorrencia o) { return inicio < o.fim && o.inicio < fim; }
    }

    private static final String PREFIXO = "[[SEGREDO_";
    private static final Pattern MARCADOR = Pattern.compile("\\[\\[SEGREDO_[A-Z_]+_\\d+]]");
    private static final Pattern CPF = Pattern.compile("(?<!\\d)\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2}(?!\\d)");
    private static final Pattern CARTAO = Pattern.compile("(?<!\\d)\\d(?:[ -]?\\d){12,18}(?!\\d)");
    /** Sem '/' e '.': URLs e nomes de dominio comuns nao viram "segredo" (tokens e webhooks tem detector proprio). */
    private static final Pattern PALAVRA_LONGA = Pattern.compile("[A-Za-z0-9+_=-]{24,}");
    private static final Pattern SO_HEX = Pattern.compile("[0-9a-fA-F]+");
    private static final Pattern UUID = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    /** Valores conhecidos curtos demais nao sao procurados (gerariam falso positivo). */
    private static final int MINIMO_VALOR_CONHECIDO = 8;

    private final DetectorDeSegredos padroes;

    public ProtecaoDeSaida(DetectorDeSegredos padroes) {
        this.padroes = padroes;
    }

    /**
     * @param textos             em ordem (prompt de sistema, historico, mensagem nova...)
     * @param valoresConhecidos  segredos cadastrados do usuario (decifrados so em memoria)
     */
    public Mascarado mascarar(List<String> textos, Collection<String> valoresConhecidos) {
        Map<String, String> valorParaMarcador = new LinkedHashMap<>();
        Map<String, Integer> numeroPorTipo = new HashMap<>();
        Map<String, Integer> porTipo = new LinkedHashMap<>();
        List<String> saida = new ArrayList<>(textos.size());
        for (String original : textos) {
            String texto = neutralizar(original == null ? "" : original);
            StringBuilder sb = new StringBuilder();
            int pos = 0;
            for (Ocorrencia o : escolher(detectar(texto, valoresConhecidos))) {
                String valor = texto.substring(o.inicio(), o.fim());
                String marcador = valorParaMarcador.computeIfAbsent(valor,
                        v -> PREFIXO + o.tipo() + "_" + numeroPorTipo.merge(o.tipo(), 1, Integer::sum) + "]]");
                porTipo.merge(o.tipo(), 1, Integer::sum);
                sb.append(texto, pos, o.inicio()).append(marcador);
                pos = o.fim();
            }
            saida.add(sb.append(texto.substring(pos)).toString());
        }
        Map<String, String> marcadores = new HashMap<>();
        valorParaMarcador.forEach((valor, marcador) -> marcadores.put(marcador, valor));
        return new Mascarado(List.copyOf(saida), Map.copyOf(marcadores), Map.copyOf(porTipo));
    }

    /** Volta os valores so dos marcadores emitidos nesta requisicao; qualquer outro fica como esta. */
    public String restaurar(String texto, Map<String, String> marcadores) {
        if (texto == null || marcadores.isEmpty()) return texto;
        Matcher m = MARCADOR.matcher(texto);
        StringBuilder sb = new StringBuilder();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement(marcadores.getOrDefault(m.group(), m.group())));
        return m.appendTail(sb).toString();
    }

    /** O texto (ex.: o que vai para um terceiro) ainda tem algum marcador? */
    public static boolean temMarcador(String texto) {
        return texto != null && MARCADOR.matcher(texto).find();
    }

    private static String neutralizar(String texto) {
        return texto.replace(PREFIXO, "[ [SEGREDO_");
    }

    private List<Ocorrencia> detectar(String texto, Collection<String> conhecidos) {
        List<Ocorrencia> achados = new ArrayList<>();
        for (String valor : conhecidos) {
            if (valor == null || valor.length() < MINIMO_VALOR_CONHECIDO) continue;
            for (int i = texto.indexOf(valor); i >= 0; i = texto.indexOf(valor, i + 1))
                achados.add(new Ocorrencia(i, i + valor.length(), "CREDENCIAL", 0));
        }
        padroes.localizar(texto).forEach(t -> achados.add(new Ocorrencia(t.inicio(), t.fim(), t.tipo(), 1)));
        acharValidos(texto, CPF, ProtecaoDeSaida::cpfValido, "CPF", 2, achados);
        acharValidos(texto, CARTAO, ProtecaoDeSaida::luhnValido, "CARTAO", 3, achados);
        Matcher m = PALAVRA_LONGA.matcher(texto);
        while (m.find()) {
            String palavra = m.group();
            if (!SO_HEX.matcher(palavra).matches() && !UUID.matcher(palavra).matches() && entropia(palavra) > 4.0)
                achados.add(new Ocorrencia(m.start(), m.end(), "SEGREDO", 4));
        }
        return achados;
    }

    private static void acharValidos(String texto, Pattern p, java.util.function.Predicate<String> valido, String tipo,
                                     int prioridade, List<Ocorrencia> achados) {
        Matcher m = p.matcher(texto);
        while (m.find()) if (valido.test(m.group().replaceAll("\\D", ""))) achados.add(new Ocorrencia(m.start(), m.end(), tipo, prioridade));
    }

    /** Mais longo primeiro; no empate, maior prioridade; sem sobreposicao; devolve em ordem de posicao. */
    private static List<Ocorrencia> escolher(List<Ocorrencia> achados) {
        List<Ocorrencia> ordem = new ArrayList<>(achados);
        ordem.sort(Comparator.comparingInt(Ocorrencia::tamanho).reversed().thenComparingInt(Ocorrencia::prioridade));
        List<Ocorrencia> escolhidas = new ArrayList<>();
        for (Ocorrencia o : ordem) if (escolhidas.stream().noneMatch(o::cruza)) escolhidas.add(o);
        escolhidas.sort(Comparator.comparingInt(Ocorrencia::inicio));
        return escolhidas;
    }

    static boolean cpfValido(String d) {
        if (d.length() != 11 || d.chars().distinct().count() == 1) return false;
        return digitoCpf(d, 9) == d.charAt(9) - '0' && digitoCpf(d, 10) == d.charAt(10) - '0';
    }

    private static int digitoCpf(String d, int n) {
        int soma = 0;
        for (int i = 0; i < n; i++) soma += (d.charAt(i) - '0') * (n + 1 - i);
        int resto = 11 - soma % 11;
        return resto >= 10 ? 0 : resto;
    }

    static boolean luhnValido(String d) {
        if (d.length() < 13 || d.length() > 19) return false;
        int soma = 0;
        for (int i = 0; i < d.length(); i++) {
            int x = d.charAt(d.length() - 1 - i) - '0';
            if (i % 2 == 1) x = x * 2 > 9 ? x * 2 - 9 : x * 2;
            soma += x;
        }
        return soma % 10 == 0;
    }

    /** Entropia de Shannon em bits por caractere. Texto comum fica abaixo de 4; chaves aleatorias, acima. */
    static double entropia(String s) {
        Map<Character, Integer> freq = new HashMap<>();
        for (char c : s.toCharArray()) freq.merge(c, 1, Integer::sum);
        double h = 0;
        for (int n : freq.values()) {
            double p = (double) n / s.length();
            h -= p * (Math.log(p) / Math.log(2));
        }
        return h;
    }
}
