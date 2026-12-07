package dev.api.agente.core.application.port;

import dev.api.agente.core.domain.TipoProvedor;
import java.util.List;

/**
 * Conversa com um modelo de linguagem (formato da OpenAI ou API Messages da Anthropic). O unico bean desta porta e o
 * {@code ModeloIAProtegido}, que mascara segredos antes do envio; o adaptador de verdade so e usado por dentro dele.
 * O modelo pode pedir ferramentas ({@link Resposta#chamadas()}), mas nunca as executa: quem executa e o nosso loop.
 */
public interface ModeloIA {

    enum Papel { SISTEMA, USUARIO, ASSISTENTE, FERRAMENTA }

    /** Pedido de ferramenta feito pelo modelo. {@code argumentos} e um JSON (como o modelo mandou). */
    record ChamadaFerramenta(String id, String nome, String argumentos) { }

    /**
     * Uma mensagem da conversa.
     *
     * @param chamadas       so em ASSISTENTE: ferramentas pedidas pelo modelo
     * @param idChamada      so em FERRAMENTA: a qual pedido este resultado responde
     * @param nomeFerramenta so em FERRAMENTA
     */
    record Mensagem(Papel papel, String texto, List<ChamadaFerramenta> chamadas, String idChamada, String nomeFerramenta) {
        public Mensagem {
            texto = texto == null ? "" : texto;
            chamadas = chamadas == null ? List.of() : List.copyOf(chamadas);
        }

        public Mensagem(Papel papel, String texto) {
            this(papel, texto, List.of(), null, null);
        }

        public static Mensagem pedido(String texto, List<ChamadaFerramenta> chamadas) {
            return new Mensagem(Papel.ASSISTENTE, texto, chamadas, null, null);
        }

        public static Mensagem resultado(String idChamada, String nomeFerramenta, String texto) {
            return new Mensagem(Papel.FERRAMENTA, texto, List.of(), idChamada, nomeFerramenta);
        }
    }

    /** Ferramenta oferecida ao modelo: nome, descricao e o JSON Schema dos argumentos. */
    record Ferramenta(String nome, String descricao, String esquemaJson) { }

    /**
     * Onde e como chamar; o tipo decide o formato (Messages da Anthropic ou o da OpenAI). A chave so existe em memoria
     * durante a chamada e nunca aparece em toString/log.
     */
    record Conexao(long provedorId, TipoProvedor tipo, String urlBase, String chave, String modelo) {
        @Override
        public String toString() {
            return "Conexao[provedor=" + provedorId + ", tipo=" + tipo + ", urlBase=" + urlBase + ", modelo=" + modelo
                    + ", chave=****]";
        }
    }

    /**
     * @param chamadas           ferramentas pedidas (vazio = resposta final)
     * @param segredosMascarados quantos trechos o proxy de saida trocou por marcadores (0 = nenhum)
     */
    record Resposta(String texto, List<ChamadaFerramenta> chamadas, int segredosMascarados) {
        public Resposta {
            texto = texto == null ? "" : texto;
            chamadas = chamadas == null ? List.of() : List.copyOf(chamadas);
        }
    }

    Resposta responder(Conexao conexao, List<Mensagem> mensagens, List<Ferramenta> ferramentas, int maxTokens);
}
