package dev.api.docs.core;

import dev.api.docs.UsuarioDeTeste;
import dev.api.shared.core.RecursoNaoEncontradoException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.api.docs.BeansDeTeste;
import dev.api.docs.core.application.AnexoService;
import dev.api.docs.core.application.DocumentoService;
import dev.api.docs.core.application.DocumentoService.EdicaoNota;
import dev.api.docs.core.application.DocumentoService.FiltroNotas;
import dev.api.docs.core.application.DocumentoService.NovaNota;
import dev.api.docs.core.domain.Documento;
import dev.api.docs.core.domain.ResumoDocumento;
import dev.api.docs.core.domain.TipoDocumento;
import dev.api.shared.core.ConflitoException;
import dev.api.shared.core.DadosInvalidosException;
import java.nio.charset.StandardCharsets;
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

/** Servicos de notas e anexos sobre os adaptadores JPA num Postgres real, sem transacao envolvendo o teste. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(BeansDeTeste.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class DocumentoServiceTest {
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    DocumentoService notas;
    @Autowired
    AnexoService anexos;
    @Autowired
    BeansDeTeste.RelogioDeTeste relogio;
    @Autowired
    UsuarioDeTeste usuarioDeTeste;

    @BeforeEach
    void limpar() {
        jdbc.execute("TRUNCATE documento, documento_versao, anexo, contato RESTART IDENTITY CASCADE");
    }

    private Documento nova(String caminho, String conteudo, String... tags) {
        return notas.criar(new NovaNota(caminho, conteudo, List.of(tags)));
    }

    private List<String> buscar(String texto) {
        return notas.buscar(new FiltroNotas(texto, null, null, null, null, null, null)).stream()
                .map(ResumoDocumento::caminho).toList();
    }

    @Test
    void buscaSemAcentoPeloRadicalEComTituloPesandoMais() {
        nova("guardian/projects/mp/reunioes/2026-11-20-virada.md", "# Reunião de virada\nFalamos de cancelamentos no checkout.");
        nova("guardian/projects/mp/README.md", "# Mercado Pago\nVisao geral. Cada reuniao gera uma ata.");
        nova("guardian/dailies/2026-11-16-daily.md", "# Daily 16/11\nNada sobre o assunto.");

        assertThat(buscar("reuniao")).containsExactly(
                "guardian/projects/mp/reunioes/2026-11-20-virada.md", "guardian/projects/mp/README.md");
        assertThat(buscar("cancelamento")).containsExactly("guardian/projects/mp/reunioes/2026-11-20-virada.md");
        var trecho = notas.buscar(new FiltroNotas("cancelamento", null, null, null, null, null, null)).get(0).trecho();
        assertThat(trecho).contains("**cancelamentos**");
    }

    @Test
    void entradaEstranhaNaBuscaNaoQuebra() {
        nova("guardian/infra/acessos.md", "# Acessos");
        for (String estranho : List.of("\"", "&", ":*", "'; DROP TABLE documento; --", "!!!", "a & | !b"))
            assertThat(buscar(estranho)).isNotNull();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM documento", Long.class)).isEqualTo(1);
    }

    @Test
    void filtrosPorSquadTipoETagEOrdemPorDataSemBusca() {
        nova("guardian/dailies/2026-11-16-daily.md", "# D1", "daily");
        nova("guardian/dailies/2026-11-17-daily.md", "# D2", "daily", "gmud");
        nova("tela-web/dailies/2026-11-18-daily.md", "# D3", "daily");

        var filtro = new FiltroNotas(null, "guardian", null, TipoDocumento.DAILY, null, null, null);
        assertThat(notas.buscar(filtro)).extracting(ResumoDocumento::titulo).containsExactly("D2", "D1");
        assertThat(notas.buscar(new FiltroNotas(null, null, null, null, "gmud", null, null)))
                .extracting(ResumoDocumento::titulo).containsExactly("D2");
        assertThat(notas.buscar(new FiltroNotas(null, null, null, null, null, 2, 1)))
                .extracting(ResumoDocumento::titulo).containsExactly("D1");
    }

    @Test
    void edicaoComVersaoAntigaDaConflitoEOHistoricoGuardaAAnterior() {
        Documento v1 = nova("guardian/infra/acessos.md", "# Acessos\nversao 1");
        relogio.adiantarSegundos(60);
        Documento v2 = notas.atualizar(v1.id(), new EdicaoNota(null, "# Acessos\nversao 2", null, 1));

        assertThat(v2.versao()).isEqualTo(2);
        assertThatThrownBy(() -> notas.atualizar(v1.id(), new EdicaoNota(null, "# sobrescreveria", null, 1)))
                .isInstanceOf(ConflitoException.class).hasMessageContaining("versao atual 2");
        assertThat(notas.versoes(v1.id())).singleElement()
                .satisfies(v -> assertThat(v.conteudoMd()).isEqualTo("# Acessos\nversao 1"));

        Documento v3 = notas.restaurarVersao(v1.id(), 1, 2);
        assertThat(v3.versao()).isEqualTo(3);
        assertThat(v3.conteudoMd()).isEqualTo("# Acessos\nversao 1");
        assertThat(notas.obter(v1.id()).versao()).isEqualTo(3);
        assertThat(notas.versoes(v1.id())).hasSize(2);
    }

    @Test
    void moverParaCaminhoOcupadoDaConflito() {
        nova("guardian/a.md", "# A");
        Documento b = nova("guardian/b.md", "# B");
        assertThatThrownBy(() -> notas.atualizar(b.id(), new EdicaoNota("guardian/a.md", "# B", null, 1)))
                .isInstanceOf(ConflitoException.class);
        Documento movida = notas.atualizar(b.id(), new EdicaoNota("guardian/projects/x/README.md", "# B", null, 1));
        assertThat(movida.caminho().tipo()).isEqualTo(TipoDocumento.README);
        assertThat(notas.obterPorCaminho("guardian/projects/x/README.md").id()).isEqualTo(b.id());
    }

    @Test
    void lixeiraTiraDaBuscaEDaArvoreERestaurarDevolve() {
        Documento d = nova("guardian/projects/mp/README.md", "# Mercado Pago");
        notas.excluir(d.id());

        assertThat(buscar("mercado")).isEmpty();
        assertThat(notas.arvore()).isEmpty();
        assertThat(notas.lixeira()).extracting(ResumoDocumento::id).containsExactly(d.id());
        assertThatThrownBy(() -> notas.atualizar(d.id(), new EdicaoNota(null, "# x", null, 1)))
                .isInstanceOf(ConflitoException.class);

        notas.restaurar(d.id());
        assertThat(buscar("mercado")).hasSize(1);
        assertThat(notas.arvore()).singleElement().satisfies(s -> {
            assertThat(s.squad()).isEqualTo("guardian");
            assertThat(s.projetos()).singleElement().satisfies(p -> assertThat(p.projeto()).isEqualTo("mp"));
        });
    }

    @Test
    void notaComSegredoERecusadaSemExporOValor() {
        String token = "ghp_" + "x".repeat(36);
        assertThatThrownBy(() -> nova("guardian/infra/acessos.md", "# Acessos\n\ntoken " + token))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessageContaining("TOKEN_GITHUB na linha 3")
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain(token));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM documento", Long.class)).isZero();
    }

    @Test
    void anexoValidaTipoRealNomeERepetidoEApagaComANota() {
        Documento d = nova("guardian/projects/mp/README.md", "# MP");
        var pdf = anexos.anexar(d.id(), "resumo.pdf", "%PDF-1.7 conteudo".getBytes(StandardCharsets.US_ASCII));

        assertThat(anexos.baixar(pdf.id()).dados()).startsWith((byte) '%');
        assertThat(pdf.sha256()).hasSize(64);
        assertThatThrownBy(() -> anexos.anexar(d.id(), "resumo.pdf", "%PDF-2".getBytes(StandardCharsets.US_ASCII)))
                .isInstanceOf(ConflitoException.class);
        assertThatThrownBy(() -> anexos.anexar(d.id(), "virus.pdf", new byte[]{'M', 'Z', 0}))
                .hasMessageContaining("nao confere");
        assertThatThrownBy(() -> anexos.anexar(d.id(), "../fora.txt", "oi".getBytes(StandardCharsets.UTF_8)))
                .hasMessageContaining("nome de anexo invalido");

        jdbc.update("DELETE FROM documento WHERE id = ?", d.id());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM anexo", Long.class)).isZero();
    }

    /** Isolamento: o usuario 2 nao busca, le, edita nem baixa nada do usuario 1. */
    @Test
    void outroUsuarioNaoVeNotasNemAnexosDoPrimeiro() {
        Documento d = nova("guardian/projects/mp/README.md", "# Mercado Pago");
        var anexo = anexos.anexar(d.id(), "a.txt", "conteudo".getBytes(StandardCharsets.UTF_8));
        usuarioDeTeste.trocarPara(2);
        try {
            assertThat(buscar("mercado")).isEmpty();
            assertThat(notas.arvore()).isEmpty();
            assertThatThrownBy(() -> notas.obter(d.id())).isInstanceOf(RecursoNaoEncontradoException.class);
            assertThatThrownBy(() -> notas.atualizar(d.id(), new EdicaoNota(null, "# x", null, 1)))
                    .isInstanceOf(RecursoNaoEncontradoException.class);
            assertThatThrownBy(() -> anexos.baixar(anexo.id())).isInstanceOf(RecursoNaoEncontradoException.class);
            assertThatThrownBy(() -> anexos.anexar(d.id(), "b.txt", "x".getBytes(StandardCharsets.UTF_8)))
                    .isInstanceOf(RecursoNaoEncontradoException.class);
            // o mesmo caminho pode existir para outro usuario
            assertThat(nova("guardian/projects/mp/README.md", "# Do usuario 2").id()).isNotEqualTo(d.id());
        } finally {
            usuarioDeTeste.trocarPara(1);
        }
        assertThat(notas.obter(d.id()).titulo()).isEqualTo("Mercado Pago");
    }
}
