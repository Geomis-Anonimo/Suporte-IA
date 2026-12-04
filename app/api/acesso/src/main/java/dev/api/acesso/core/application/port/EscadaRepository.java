package dev.api.acesso.core.application.port;

import dev.api.acesso.core.domain.EscadaDeEspera;
import java.time.Instant;
import java.util.Optional;

public interface EscadaRepository {
    Optional<EscadaDeEspera> buscar(String chave);

    void salvar(EscadaDeEspera escada, Instant agora);

    void apagar(String chave);

    /** Limpeza: escadas sem espera ativa e paradas desde antes de {@code limite}. */
    void apagarParadasAntesDe(Instant limite);
}
