package dev.api.acesso.infra.persistence;

import dev.api.acesso.core.application.port.AcessoLogRepository;
import dev.api.acesso.core.domain.Registros.RegistroAcesso;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;

/** Adaptador JPA da porta {@link AcessoLogRepository}. */
public class JpaAcessoLogRepository implements AcessoLogRepository {
    private final AcessoLogJpaRepository jpa;

    public JpaAcessoLogRepository(AcessoLogJpaRepository jpa) { this.jpa = jpa; }

    @Override
    public void registrar(RegistroAcesso registro) { jpa.save(AcessoLogEntity.de(registro)); }

    @Override
    public List<RegistroAcesso> listar(long usuarioId, int limite) {
        return jpa.findByUsuarioIdOrderByQuandoDescIdDesc(usuarioId, Limit.of(limite)).stream()
                .map(AcessoLogEntity::paraDominio).toList();
    }

    @Override
    public void apagarAntesDe(Instant limite) { jpa.apagarAntesDe(limite); }
}
