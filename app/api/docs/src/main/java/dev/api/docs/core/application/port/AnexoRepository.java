package dev.api.docs.core.application.port;

import dev.api.docs.core.domain.Anexo;
import java.util.List;
import java.util.Optional;

public interface AnexoRepository {

    Anexo inserir(Anexo anexo, byte[] dados);

    /** Metadados dos anexos da nota, por nome (sem os bytes). */
    List<Anexo> listar(long documentoId);

    Optional<Anexo> buscar(long id);

    Optional<byte[]> dados(long id);

    boolean existeNome(long documentoId, String nome);

    boolean remover(long id);
}
