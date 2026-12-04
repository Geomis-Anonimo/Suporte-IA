package dev.api.agente.core.application;

import dev.api.agente.core.application.port.ModeloIA;
import dev.api.agente.core.application.port.UsoRepository;
import dev.api.agente.core.application.protecao.ProtecaoDeSaida;
import dev.api.agente.core.application.protecao.ProtecaoDeSaida.Mascarado;
import java.util.ArrayList;
import java.util.List;

/**
 * O unico {@link ModeloIA} que o resto do sistema enxerga: mascara todo o conteudo antes de mandar ao modelo de
 * verdade e restaura a resposta (destino: a propria pessoa, na PWA/api). Os valores conhecidos sao as chaves de IA
 * cadastradas pelo usuario, decifradas so em memoria. Nada mascarado e gravado: so a contagem por tipo.
 * <p>
 * O texto de toda mensagem e mascarado, inclusive o resultado das ferramentas. Os argumentos dos pedidos de
 * ferramenta voltam como o modelo mandou (com marcadores, nunca restaurados): uma ferramenta nunca recebe um segredo.
 */
public class ModeloIAProtegido implements ModeloIA {
    private final ModeloIA real;
    private final ProtecaoDeSaida protecao;
    private final SegredosDoUsuario segredos;
    private final UsoRepository uso;

    public ModeloIAProtegido(ModeloIA real, ProtecaoDeSaida protecao, SegredosDoUsuario segredos, UsoRepository uso) {
        this.real = real;
        this.protecao = protecao;
        this.segredos = segredos;
        this.uso = uso;
    }

    @Override
    public Resposta responder(Conexao conexao, List<Mensagem> mensagens, List<Ferramenta> ferramentas, int maxTokens) {
        Mascarado m = protecao.mascarar(mensagens.stream().map(Mensagem::texto).toList(), segredos.valores());
        List<Mensagem> mascaradas = new ArrayList<>(mensagens.size());
        for (int i = 0; i < mensagens.size(); i++) {
            Mensagem original = mensagens.get(i);
            mascaradas.add(new Mensagem(original.papel(), m.textos().get(i), original.chamadas(), original.idChamada(),
                    original.nomeFerramenta()));
        }
        m.porTipo().forEach(uso::registrarMascaramento);
        Resposta r = real.responder(conexao, mascaradas, ferramentas, maxTokens);
        return new Resposta(protecao.restaurar(r.texto(), m.marcadores()), r.chamadas(), m.total());
    }
}
