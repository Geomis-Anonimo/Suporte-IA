package dev.api.agente.core.application.port;

import java.math.BigDecimal;
import java.util.List;

/** Recursos que so o OpenRouter tem: lista de modelos e uso/limite da chave. */
public interface CatalogoDeModelos {

    /** Preco em US$ por 1 milhao de tokens. So entram modelos que aceitam ferramentas (tools). */
    record ModeloDisponivel(String id, String nome, BigDecimal entradaPorMilhao, BigDecimal saidaPorMilhao) { }

    /** Uso e limite da chave em US$ (limite nulo = sem limite definido no painel do OpenRouter). */
    record UsoDaChave(BigDecimal uso, BigDecimal limite) { }

    List<ModeloDisponivel> modelos(ModeloIA.Conexao conexao);

    UsoDaChave usoDaChave(ModeloIA.Conexao conexao);
}
