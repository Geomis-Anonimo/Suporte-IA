package dev.api.acesso.core.application.port;

import dev.api.acesso.core.domain.Registros.RegistroAcesso;
import java.time.Instant;
import java.util.List;

public interface AcessoLogRepository {
    void registrar(RegistroAcesso registro);

    /** Mais recentes primeiro. */
    List<RegistroAcesso> listar(long usuarioId, int limite);

    void apagarAntesDe(Instant limite);
}
