package dev.api.agente.infra.persistence;

import dev.api.agente.core.application.port.WhatsappRepository;
import dev.api.agente.core.domain.ConfigWhatsapp;
import dev.api.agente.core.domain.Monitorado;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.UsuarioAtualPort;
import java.util.List;
import java.util.Optional;

/** Adaptador JPA de {@link WhatsappRepository}: o usuario sai da sessao, exceto nos metodos do sistema. */
public class JpaWhatsappRepository implements WhatsappRepository {
    private final WhatsappConfigJpaRepository configs;
    private final MonitoradoJpaRepository monitorados;
    private final UsuarioAtualPort usuario;

    public JpaWhatsappRepository(WhatsappConfigJpaRepository configs, MonitoradoJpaRepository monitorados,
                                 UsuarioAtualPort usuario) {
        this.configs = configs;
        this.monitorados = monitorados;
        this.usuario = usuario;
    }

    @Override
    public ConfigWhatsapp config() {
        return configDe(usuario.id());
    }

    @Override
    public void salvarConfig(ConfigWhatsapp config) {
        configs.save(WhatsappConfigEntity.de(usuario.id(), config));
    }

    @Override
    public List<Monitorado> monitorados() {
        return monitorados.findByUsuarioIdOrderByNomeAsc(usuario.id()).stream().map(MonitoradoEntity::paraDominio).toList();
    }

    @Override
    public Optional<Monitorado> monitorado(long id) {
        return monitorados.findByIdAndUsuarioId(id, usuario.id()).map(MonitoradoEntity::paraDominio);
    }

    @Override
    public Monitorado salvar(Monitorado m) {
        long dono = usuario.id();
        if (m.id() != null && !monitorados.existsByIdAndUsuarioId(m.id(), dono))
            throw new RecursoNaoEncontradoException("Monitorado " + m.id() + " nao encontrado");
        // jid repetido: a constraint unica do banco recusa (vira 409 no tratador de erros)
        return monitorados.save(MonitoradoEntity.de(dono, m)).paraDominio();
    }

    @Override
    public boolean remover(long id) {
        return monitorados.apagar(id, usuario.id()) > 0;
    }

    @Override
    public ConfigWhatsapp configDe(long usuarioId) {
        return configs.findById(usuarioId).map(WhatsappConfigEntity::paraDominio).orElse(ConfigWhatsapp.padrao());
    }

    @Override
    public Optional<Monitorado> monitoradoAtivoDe(long usuarioId, String jid) {
        return monitorados.findByUsuarioIdAndJidAndAtivoTrue(usuarioId, jid).map(MonitoradoEntity::paraDominio);
    }
}
