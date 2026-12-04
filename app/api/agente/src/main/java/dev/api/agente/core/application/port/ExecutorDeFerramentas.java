package dev.api.agente.core.application.port;

import dev.api.agente.core.application.port.ModeloIA.ChamadaFerramenta;
import dev.api.agente.core.application.port.ModeloIA.Ferramenta;
import java.util.List;

/**
 * Ferramentas que o agente pode usar e quem as executa. A execucao usa as rotas da propria api com a credencial
 * de quem esta conversando: a ferramenta tem exatamente as permissoes (e o isolamento) do usuario.
 */
public interface ExecutorDeFerramentas {

    /** Resultado de uma ferramenta: o {@code conteudo} volta para o modelo; o {@code resumo} aparece para a pessoa. */
    record Resultado(boolean ok, String conteudo, String resumo) { }

    List<Ferramenta> ferramentas();

    /** @param credencial o cabecalho Authorization de quem conversa ("Bearer ...") */
    Resultado executar(ChamadaFerramenta chamada, String credencial);
}
