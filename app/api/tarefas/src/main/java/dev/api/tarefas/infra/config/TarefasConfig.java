package dev.api.tarefas.infra.config;

import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.port.UsuarioAtualPort;
import dev.api.tarefas.core.application.ProjetoService;
import dev.api.tarefas.core.application.SquadService;
import dev.api.tarefas.core.application.TarefaService;
import dev.api.tarefas.core.application.port.ProjetoRepository;
import dev.api.tarefas.core.application.port.SquadRepository;
import dev.api.tarefas.core.application.port.TarefaRepository;
import dev.api.tarefas.infra.persistence.JpaProjetoRepository;
import dev.api.tarefas.infra.persistence.JpaSquadRepository;
import dev.api.tarefas.infra.persistence.JpaTarefaRepository;
import dev.api.tarefas.infra.persistence.ProjetoJpaRepository;
import dev.api.tarefas.infra.persistence.SquadJpaRepository;
import dev.api.tarefas.infra.persistence.TarefaJpaRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Modulo tarefas: liga as portas do core aos adaptadores. RelogioPort vem do modulo shared; UsuarioAtualPort (quem
 * esta logado, para isolar os dados por usuario) vem do modulo acesso.
 */
@Configuration
public class TarefasConfig {

    @Bean
    SquadRepository squadRepository(SquadJpaRepository jpa, UsuarioAtualPort u) { return new JpaSquadRepository(jpa, u); }

    @Bean
    ProjetoRepository projetoRepository(ProjetoJpaRepository jpa, UsuarioAtualPort u) { return new JpaProjetoRepository(jpa, u); }

    @Bean
    TarefaRepository tarefaRepository(TarefaJpaRepository jpa, UsuarioAtualPort u) { return new JpaTarefaRepository(jpa, u); }

    @Bean
    SquadService squadService(SquadRepository s, ProjetoRepository p, TarefaRepository t) { return new SquadService(s, p, t); }

    @Bean
    ProjetoService projetoService(SquadRepository s, ProjetoRepository p, TarefaRepository t) {
        return new ProjetoService(s, p, t);
    }

    @Bean
    TarefaService tarefaService(SquadRepository s, ProjetoRepository p, TarefaRepository t, RelogioPort relogio) {
        return new TarefaService(s, p, t, relogio);
    }
}
