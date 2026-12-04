package dev.api.tarefas.infra.config;

import dev.api.shared.core.port.RelogioPort;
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

/** Modulo tarefas: liga as portas do core aos adaptadores. RelogioPort vem do modulo shared. */
@Configuration
public class TarefasConfig {

    @Bean
    SquadRepository squadRepository(SquadJpaRepository jpa) { return new JpaSquadRepository(jpa); }

    @Bean
    ProjetoRepository projetoRepository(ProjetoJpaRepository jpa) { return new JpaProjetoRepository(jpa); }

    @Bean
    TarefaRepository tarefaRepository(TarefaJpaRepository jpa) { return new JpaTarefaRepository(jpa); }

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
