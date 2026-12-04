package dev.api.agente.core.application.port;

import java.util.List;

/**
 * Conversa com um modelo de linguagem num endpoint compativel com OpenAI. O unico bean desta porta e o
 * {@code ModeloIAProtegido}, que mascara segredos antes do envio; o adaptador de verdade so e usado por dentro dele.
 */
public interface ModeloIA {

    enum Papel { SISTEMA, USUARIO, ASSISTENTE }

    record Mensagem(Papel papel, String texto) { }

    /** Onde e como chamar. A chave so existe em memoria durante a chamada e nunca aparece em toString/log. */
    record Conexao(long provedorId, String urlBase, String chave, String modelo) {
        @Override
        public String toString() {
            return "Conexao[provedor=" + provedorId + ", urlBase=" + urlBase + ", modelo=" + modelo + ", chave=****]";
        }
    }

    /** {@code segredosMascarados}: quantos trechos o proxy de saida trocou por marcadores (0 = nenhum). */
    record Resposta(String texto, int segredosMascarados) { }

    Resposta responder(Conexao conexao, List<Mensagem> mensagens, int maxTokens);
}
