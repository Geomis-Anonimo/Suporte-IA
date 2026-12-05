package dev.api.agente.core.application;

import static org.assertj.core.api.Assertions.assertThat;

import dev.api.agente.PostgresDeTeste;
import dev.api.agente.UsuarioDeTeste;
import dev.api.agente.core.application.ConversaServiceTest.ExecutorFalso;
import dev.api.agente.core.application.ConversaServiceTest.ModeloFalso;
import dev.api.agente.core.application.ProvedorService.DadosProvedor;
import dev.api.agente.core.application.port.ModeloIA;
import dev.api.agente.core.application.port.ModeloIA.ChamadaFerramenta;
import dev.api.agente.core.application.port.VinculoDiscordRepository;
import dev.api.agente.core.domain.TipoProvedor;
import dev.api.agente.infra.config.AgenteConfig;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Bot do Discord sem conectar ao Discord: vinculo por codigo, quem nao e dono e ignorado, conversa como o dono. */
@DataJpaTest(properties = "agente.chave-mestra=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({AgenteConfig.class, PostgresDeTeste.class, ConversaServiceTest.Beans.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AtendimentoDiscordTest {
    private static final String DONO = "111111111111111111";
    private static final String ESTRANHO = "999999999999999999";

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    AtendimentoDiscord atendimento;
    @Autowired
    DiscordService discord;
    @Autowired
    VinculoDiscordRepository vinculos;
    @Autowired
    ConversaService conversas;
    @Autowired
    ProvedorService provedores;
    @Autowired
    ModeloFalso modelo;
    @Autowired
    ExecutorFalso executor;
    @Autowired
    UsuarioDeTeste usuario;

    @BeforeEach
    void preparar() {
        jdbc.execute("TRUNCATE provedor_ia, agente_config, uso_ia, mascaramento, conversa, mensagem, discord_vinculo "
                + "RESTART IDENTITY CASCADE");
        usuario.trocarPara(1);
        usuario.liberarTodos();
        modelo.roteiro.clear();
        modelo.recebidos.clear();
        modelo.sempreFerramenta = false;
        executor.credenciais.clear();
    }

    private void vincularDono() {
        String codigo = discord.gerarCodigo().codigo();
        assertThat(atendimento.receber(DONO, "vincular " + codigo, null)).get().asString().startsWith("Pronto");
    }

    private void provedorPronto() {
        var p = provedores.criar(new DadosProvedor(TipoProvedor.PERSONALIZADO, "P", "https://8.8.8.8/v1", "modelo-x", null));
        provedores.definirChave(p.id(), "chave-do-provedor-123");
        provedores.ativar(p.id());
    }

    @Test
    void quemNaoVinculouEIgnoradoSemResposta() {
        assertThat(atendimento.receber(ESTRANHO, "oi, lista minhas tarefas", null)).isEmpty();
        assertThat(modelo.recebidos).isEmpty();
    }

    @Test
    void vinculaComOCodigoGeradoNaPwaMesmoEmMinusculas() {
        String codigo = discord.gerarCodigo().codigo();

        var resposta = atendimento.receber(DONO, "vincular " + codigo.toLowerCase(Locale.ROOT), null);

        assertThat(resposta).get().asString().startsWith("Pronto");
        assertThat(vinculos.discordDo(1)).contains(DONO);
        assertThat(discord.estado().vinculado()).isTrue();
        assertThat(discord.estado().botLigado()).isFalse(); // testes nunca conectam ao Discord
    }

    @Test
    void codigoErradoOuJaUsadoNaoVincula() {
        String codigo = discord.gerarCodigo().codigo();
        assertThat(atendimento.receber(ESTRANHO, "vincular ABCDEFGH", null)).get().asString().contains("inválido");
        assertThat(atendimento.receber(DONO, "vincular " + codigo, null)).get().asString().startsWith("Pronto");
        // o codigo e de uso unico
        assertThat(atendimento.receber(ESTRANHO, "vincular " + codigo, null)).get().asString().contains("inválido");
        assertThat(vinculos.usuarioDoDiscord(ESTRANHO)).isEmpty();
    }

    @Test
    void passouDoLimiteDeTentativasNemOCodigoCertoVale() {
        String codigo = discord.gerarCodigo().codigo();
        for (int i = 0; i < DiscordService.TENTATIVAS_POR_HORA; i++) atendimento.receber(ESTRANHO, "vincular ZZZZZZZZ", null);

        assertThat(atendimento.receber(ESTRANHO, "vincular " + codigo, null)).get().asString().contains("inválido");
        assertThat(vinculos.usuarioDoDiscord(ESTRANHO)).isEmpty();
    }

    @Test
    void discordDeUmaContaNaoEntraNaContaDeOutra() {
        vincularDono();
        usuario.trocarPara(2);
        String codigoDoDois = discord.gerarCodigo().codigo();

        // o Discord do usuario 1 tenta usar o codigo do usuario 2: ja e vinculado, entao o "vincular" vira conversa
        // do proprio usuario 1 (nao toca na conta 2)
        usuario.trocarPara(1);
        provedorPronto();
        modelo.roteiro.add(new ModeloIA.Resposta("ok", List.of(), 0));
        atendimento.receber(DONO, "vincular " + codigoDoDois, null);
        assertThat(vinculos.discordDo(2)).isEmpty();
        assertThat(vinculos.usuarioDoDiscord(DONO)).contains(1L);
    }

    @Test
    void donoConversaComoSeEstivesseNaPwaESemSegredoNaResposta() {
        vincularDono();
        provedorPronto();
        modelo.roteiro.add(new ModeloIA.Resposta("", List.of(
                new ChamadaFerramenta("call_1", "criar_tarefa", "{\"squadId\":1,\"titulo\":\"Revisar GMUD\"}")), 0));
        String chave = "sk-or-v1-" + "a1".repeat(20);
        modelo.roteiro.add(new ModeloIA.Resposta("Criei a #7. A chave e " + chave, List.of(), 0));

        String resposta = atendimento.receber(DONO, "cria uma tarefa pra revisar a GMUD", "⏰ Daily em 5 min").orElseThrow();

        assertThat(resposta).startsWith("🔧 criar_tarefa\nCriei a #7.").doesNotContain(chave).contains("[[SEGREDO_");
        assertThat(executor.credenciais).containsExactly(UsuarioDeTeste.CREDENCIAL_DO_BOT);
        // o aviso citado vai junto, como contexto
        assertThat(modelo.recebidos.get(0)).anySatisfy(m -> assertThat(m.texto()).contains("Daily em 5 min"));
        // a conversa e do dono, no canal DISCORD; a proxima mensagem continua nela
        assertThat(conversas.listar()).singleElement().satisfies(c -> assertThat(c.canal()).isEqualTo("DISCORD"));
        modelo.roteiro.add(new ModeloIA.Resposta("De nada", List.of(), 0));
        atendimento.receber(DONO, "valeu", null);
        assertThat(conversas.listar()).hasSize(1);

        assertThat(atendimento.receber(DONO, "nova", null)).contains("Nova conversa começada.");
        assertThat(conversas.listar()).hasSize(2);
    }

    @Test
    void contaDesativadaNaoConversa() {
        vincularDono();
        usuario.bloquear(1);
        assertThat(atendimento.receber(DONO, "oi", null)).isEmpty();
        assertThat(modelo.recebidos).isEmpty();
    }

    @Test
    void semProvedorAvisaOQueFalta() {
        vincularDono();
        assertThat(atendimento.receber(DONO, "oi", null)).get().asString().contains("provedor de IA ativo");
    }

    @Test
    void desvincularParaDeAtender() {
        vincularDono();
        assertThat(discord.desvincular()).isTrue();
        assertThat(atendimento.receber(DONO, "oi", null)).isEmpty();
    }
}
