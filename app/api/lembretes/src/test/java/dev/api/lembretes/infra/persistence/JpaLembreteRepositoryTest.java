package dev.api.lembretes.infra.persistence;

import dev.api.lembretes.core.application.LembreteNaoEncontradoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;

import dev.api.lembretes.PostgresDeTeste;
import dev.api.lembretes.UsuarioDeTeste;
import dev.api.lembretes.core.domain.Lembrete;
import dev.api.lembretes.core.domain.Participante;
import dev.api.lembretes.core.domain.Recorrencia;
import dev.api.lembretes.core.domain.StatusDisparo;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Adaptadores JPA de lembretes num Postgres real (Testcontainers), com as migracoes Flyway do modulo. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(PostgresDeTeste.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class JpaLembreteRepositoryTest {

    private static final Instant CRIADO = Instant.parse("2026-11-13T12:00:00Z");

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    LembreteJpaRepository lembreteJpa;
    @Autowired
    DisparoJpaRepository disparoJpa;

    private final UsuarioDeTeste usuario = new UsuarioDeTeste();
    private JpaLembreteRepository lembretes;
    private JpaDisparoRepository disparos;

    @BeforeEach
    void preparar() {
        jdbc.execute("TRUNCATE disparo, lembrete RESTART IDENTITY CASCADE");
        lembretes = new JpaLembreteRepository(lembreteJpa, usuario);
        disparos = new JpaDisparoRepository(disparoJpa);
    }

    private Lembrete novo(String titulo, Recorrencia recorrencia, Instant ocorrencia, boolean ativo) {
        return new Lembrete(null, titulo, "descricao", "mensagem", recorrencia, 5, "guardian/README.md",
                List.of(new Participante("Ana", "Omne")), ocorrencia, ativo, CRIADO);
    }

    @Test
    void gravaELeTodosOsTiposDeRecorrenciaSemPerderCampos() {
        List<Recorrencia> tipos = List.of(
                new Recorrencia.Unica(LocalDateTime.parse("2026-11-20T15:00")),
                new Recorrencia.Diaria(LocalTime.parse("09:30")),
                new Recorrencia.Semanal(DayOfWeek.THURSDAY, LocalTime.parse("10:00")),
                new Recorrencia.Mensal(15, LocalTime.parse("08:00")));

        for (Recorrencia r : tipos) {
            Lembrete salvo = lembretes.salvar(novo("r", r, Instant.parse("2026-11-20T18:00:00Z"), true));
            Lembrete lido = lembretes.buscarPorId(salvo.id()).orElseThrow();
            assertThat(lido).isEqualTo(salvo);
            assertThat(lido.recorrencia()).isEqualTo(r);
            assertThat(lido.participantes()).containsExactly(new Participante("Ana", "Omne"));
        }
    }

    @Test
    void atualizaQuandoTemId() {
        Lembrete salvo = lembretes.salvar(novo("antes", new Recorrencia.Diaria(LocalTime.NOON), null, true));
        lembretes.salvar(new Lembrete(salvo.id(), "depois", null, null, salvo.recorrencia(), 0, null, List.of(),
                null, false, CRIADO));

        Lembrete lido = lembretes.buscarPorId(salvo.id()).orElseThrow();
        assertThat(lido.titulo()).isEqualTo("depois");
        assertThat(lido.ativo()).isFalse();
        assertThat(lido.participantes()).isEmpty();
    }

    @Test
    void listaPelaProximaOcorrenciaComOsSemOcorrenciaNoFim() {
        Recorrencia diaria = new Recorrencia.Diaria(LocalTime.NOON);
        lembretes.salvar(novo("sem", diaria, null, false));
        lembretes.salvar(novo("depois", diaria, Instant.parse("2026-11-21T12:00:00Z"), true));
        lembretes.salvar(novo("antes", diaria, Instant.parse("2026-11-20T12:00:00Z"), true));

        assertThat(lembretes.listar(null)).extracting(Lembrete::titulo).containsExactly("antes", "depois", "sem");
        assertThat(lembretes.listar(true)).extracting(Lembrete::titulo).containsExactly("antes", "depois");
        assertThat(lembretes.listar(false)).extracting(Lembrete::titulo).containsExactly("sem");
    }

    @Test
    void buscaSoAtivosComDisparoVencido() {
        Recorrencia diaria = new Recorrencia.Diaria(LocalTime.NOON);
        Instant limite = Instant.parse("2026-11-20T12:00:00Z");
        lembretes.salvar(novo("vencido", diaria, limite, true)); // disparo = 5 min antes do limite
        lembretes.salvar(novo("futuro", diaria, limite.plusSeconds(3600), true));
        lembretes.salvar(novo("inativo", diaria, limite, false));

        assertThat(lembretes.buscarComDisparoAte(limite)).extracting(v -> v.lembrete().titulo()).containsExactly("vencido");
    }

    @Test
    void registraCadaOcorrenciaUmaVezSoEApagaJuntoComOLembrete() {
        Lembrete l = lembretes.salvar(novo("x", new Recorrencia.Diaria(LocalTime.NOON), CRIADO, true));
        Instant ocorrencia = Instant.parse("2026-11-20T12:00:00Z");

        assertThat(disparos.registrar(l.id(), ocorrencia, ocorrencia, StatusDisparo.ENVIADO, null)).isTrue();
        assertThat(disparos.registrar(l.id(), ocorrencia, ocorrencia, StatusDisparo.ENVIADO, null)).isFalse();

        assertThat(lembretes.remover(l.id())).isTrue();
        assertThat(lembretes.remover(l.id())).isFalse();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM disparo", Long.class)).isZero();
    }

    /** Isolamento: o usuario 2 nao enxerga nem apaga lembrete do 1; o agendador (sistema) ve todos. */
    @Test
    void outroUsuarioNaoVeOLembreteMasOAgendadorVe() {
        Instant limite = Instant.parse("2026-11-20T12:00:00Z");
        Lembrete doUm = lembretes.salvar(novo("do 1", new Recorrencia.Diaria(LocalTime.NOON), limite, true));
        usuario.trocarPara(2);

        assertThat(lembretes.buscarPorId(doUm.id())).isEmpty();
        assertThat(lembretes.listar(null)).isEmpty();
        assertThat(lembretes.remover(doUm.id())).isFalse();
        assertThatThrownBy(() -> lembretes.salvar(new Lembrete(doUm.id(), "sequestro", null, null, doUm.recorrencia(), 0,
                null, List.of(), null, true, CRIADO))).isInstanceOf(LembreteNaoEncontradoException.class);

        assertThat(lembretes.buscarComDisparoAte(limite)).extracting(v -> v.lembrete().titulo() + "@" + v.usuarioId())
                .containsExactly("do 1@1");
        lembretes.atualizarAgenda(doUm.comOcorrencia(null, false));
        usuario.trocarPara(1);
        assertThat(lembretes.buscarPorId(doUm.id()).orElseThrow().ativo()).isFalse();
    }
}
