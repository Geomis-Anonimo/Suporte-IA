package dev.api.acesso.infra.persistence;

import dev.api.acesso.core.application.port.EscadaRepository;
import dev.api.acesso.core.application.port.IpBloqueadoRepository;
import dev.api.acesso.core.domain.EscadaDeEspera;
import dev.api.acesso.core.domain.Registros.IpBloqueado;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Adaptador JPA das portas {@link EscadaRepository} e {@link IpBloqueadoRepository} (protecao contra forca bruta). */
public class JpaEscadaRepository implements EscadaRepository, IpBloqueadoRepository {
    private final EscadaJpaRepository escadas;
    private final IpBloqueadoJpaRepository ips;

    public JpaEscadaRepository(EscadaJpaRepository escadas, IpBloqueadoJpaRepository ips) {
        this.escadas = escadas;
        this.ips = ips;
    }

    @Override
    public Optional<EscadaDeEspera> buscar(String chave) { return escadas.findById(chave).map(EscadaEntity::paraDominio); }

    @Override
    public void salvar(EscadaDeEspera escada, Instant agora) { escadas.save(EscadaEntity.de(escada, agora)); }

    @Override
    public void apagar(String chave) { escadas.apagar(chave); }

    @Override
    public void apagarParadasAntesDe(Instant limite) { escadas.apagarParadasAntesDe(limite); }

    @Override
    public boolean bloqueado(String ip) { return ip != null && ips.existsById(ip); }

    @Override
    public void bloquear(IpBloqueado bloqueio) { ips.save(IpBloqueadoEntity.de(bloqueio)); }

    @Override
    public boolean liberar(String ip) { return ips.apagar(ip) > 0; }

    @Override
    public List<IpBloqueado> listar() {
        return ips.findAllByOrderByBloqueadoEmDesc().stream().map(IpBloqueadoEntity::paraDominio).toList();
    }
}
