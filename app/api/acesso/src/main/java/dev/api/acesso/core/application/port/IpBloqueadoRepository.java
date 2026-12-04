package dev.api.acesso.core.application.port;

import dev.api.acesso.core.domain.Registros.IpBloqueado;
import java.util.List;

public interface IpBloqueadoRepository {
    boolean bloqueado(String ip);

    void bloquear(IpBloqueado bloqueio);

    boolean liberar(String ip);

    List<IpBloqueado> listar();
}
