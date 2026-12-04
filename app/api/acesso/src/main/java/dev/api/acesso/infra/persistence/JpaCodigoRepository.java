package dev.api.acesso.infra.persistence;

import dev.api.acesso.core.application.port.CodigoRepository;
import dev.api.acesso.core.domain.Finalidade;
import dev.api.acesso.core.domain.Registros.CodigoVerificacao;
import java.time.Instant;
import java.util.Optional;

/** Adaptador JPA da porta {@link CodigoRepository}. */
public class JpaCodigoRepository implements CodigoRepository {
    private final CodigoJpaRepository jpa;

    public JpaCodigoRepository(CodigoJpaRepository jpa) { this.jpa = jpa; }

    @Override
    public CodigoVerificacao salvar(CodigoVerificacao codigo) { return jpa.save(CodigoEntity.de(codigo)).paraDominio(); }

    @Override
    public Optional<CodigoVerificacao> buscarPorDesafio(String desafioHash) {
        return jpa.findByDesafioHash(desafioHash).map(CodigoEntity::paraDominio);
    }

    @Override
    public boolean marcarUsado(long id, Instant agora) { return jpa.marcarUsado(id, agora) == 1; }

    @Override
    public void somarTentativa(long id) { jpa.somarTentativa(id); }

    @Override
    public void invalidarAbertos(long usuarioId, Finalidade finalidade, Instant agora) {
        jpa.invalidarAbertos(usuarioId, finalidade, agora);
    }

    @Override
    public long contarCriadosDesde(long usuarioId, Instant desde) { return jpa.countByUsuarioIdAndCriadoEmAfter(usuarioId, desde); }

    @Override
    public void apagarExpiradosAntesDe(Instant limite) { jpa.apagarExpiradosAntesDe(limite); }
}
