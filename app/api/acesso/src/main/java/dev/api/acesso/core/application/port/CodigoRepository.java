package dev.api.acesso.core.application.port;

import dev.api.acesso.core.domain.Finalidade;
import dev.api.acesso.core.domain.Registros.CodigoVerificacao;
import java.time.Instant;
import java.util.Optional;

public interface CodigoRepository {
    CodigoVerificacao salvar(CodigoVerificacao codigo);

    Optional<CodigoVerificacao> buscarPorDesafio(String desafioHash);

    /** Marca como usado so se ainda nao foi (atomico): dois envios simultaneos do mesmo codigo nao passam juntos. */
    boolean marcarUsado(long id, Instant agora);

    void somarTentativa(long id);

    /** Gerar um codigo novo invalida os anteriores ainda abertos da mesma finalidade. */
    void invalidarAbertos(long usuarioId, Finalidade finalidade, Instant agora);

    long contarCriadosDesde(long usuarioId, Instant desde);

    void apagarExpiradosAntesDe(Instant limite);
}
