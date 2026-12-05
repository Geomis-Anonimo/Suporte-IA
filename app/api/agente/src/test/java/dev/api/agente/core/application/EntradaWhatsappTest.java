package dev.api.agente.core.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.api.agente.PostgresDeTeste;
import dev.api.agente.UsuarioDeTeste;
import dev.api.agente.core.application.ConversaServiceTest.ModeloFalso;
import dev.api.agente.core.application.EntradaWhatsapp.Recebida;
import dev.api.agente.core.application.ProvedorService.DadosProvedor;
import dev.api.agente.core.application.WhatsappService.DadosMonitorado;
import dev.api.agente.core.application.port.ModeloIA;
import dev.api.agente.core.application.port.WhatsappGateway;
import dev.api.agente.core.domain.Monitorado;
import dev.api.agente.core.domain.TipoProvedor;
import dev.api.agente.infra.config.AgenteConfig;
import dev.api.shared.core.DadosInvalidosException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Entrada do WhatsApp sem a Evolution: comandos so do dono no grupo do Geomis, monitorados, alerta e anti-loop. */
@DataJpaTest(properties = "agente.chave-mestra=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({AgenteConfig.class, PostgresDeTeste.class, ConversaServiceTest.Beans.class, EntradaWhatsappTest.Beans.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class EntradaWhatsappTest {
    private static final String GRUPO_GEOMIS = "120363000000000001@g.us";
    private static final String GRUPO_TRABALHO = "120363000000000002@g.us";
    private static final String INSTANCIA = "geomis-1";

    /** Evolution de mentira: guarda o que seria enviado. */
    static class WhatsappFalso implements WhatsappGateway {
        record Enviada(String instancia, String jid, String texto) { }

        final List<Enviada> enviadas = new ArrayList<>();
        Estado estado = Estado.CONECTADO;
        int proximoId = 1;

        public Estado estado(String instancia) { return estado; }
        public Optional<String> conectar(String instancia) { return Optional.of("data:image/png;base64,QR"); }
        public void desconectar(String instancia) { estado = Estado.DESCONECTADO; }
        public List<Grupo> grupos(String instancia) { return List.of(new Grupo(GRUPO_TRABALHO, "Trabalho")); }

        public String enviarTexto(String instancia, String jid, String texto) {
            enviadas.add(new Enviada(instancia, jid, texto));
            return "ENVIADA-" + proximoId++;
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Beans {
        @Bean
        @Primary
        WhatsappFalso whatsappFalso() { return new WhatsappFalso(); }
    }

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    EntradaWhatsapp entrada;
    @Autowired
    WhatsappService whatsapp;
    @Autowired
    ConversaService conversas;
    @Autowired
    ProvedorService provedores;
    @Autowired
    ModeloFalso modelo;
    @Autowired
    WhatsappFalso gateway;
    @Autowired
    UsuarioDeTeste usuario;

    @BeforeEach
    void preparar() {
        jdbc.execute("TRUNCATE provedor_ia, agente_config, uso_ia, mascaramento, conversa, mensagem, whatsapp_config, "
                + "whatsapp_monitorado RESTART IDENTITY CASCADE");
        usuario.trocarPara(1);
        usuario.liberarTodos();
        modelo.roteiro.clear();
        modelo.recebidos.clear();
        modelo.sempreFerramenta = false;
        gateway.enviadas.clear();
        gateway.estado = WhatsappGateway.Estado.CONECTADO;
        whatsapp.definirGrupoGeomis(GRUPO_GEOMIS, "Geomis");
    }

    private void provedorPronto() {
        var p = provedores.criar(new DadosProvedor(TipoProvedor.PERSONALIZADO, "P", "https://8.8.8.8/v1", "modelo-x", null));
        provedores.definirChave(p.id(), "chave-do-provedor-123");
        provedores.ativar(p.id());
    }

    private static Recebida doDono(String jid, String id, String texto) {
        return new Recebida(INSTANCIA, jid, true, id, "Você", texto);
    }

    private static Recebida deTerceiro(String jid, String texto) {
        return new Recebida(INSTANCIA, jid, false, "T-" + texto.hashCode(), "Fulano", texto);
    }

    @Test
    void comandoDoDonoNoGrupoDoGeomisViraConversaEAResposta() {
        provedorPronto();
        modelo.roteiro.add(new ModeloIA.Resposta("Você tem 3 tarefas.", List.of(), 0));

        entrada.receber(doDono(GRUPO_GEOMIS, "M1", "quais minhas tarefas?"));

        assertThat(gateway.enviadas).singleElement().satisfies(e -> {
            assertThat(e.instancia()).isEqualTo(INSTANCIA);
            assertThat(e.jid()).isEqualTo(GRUPO_GEOMIS);
            assertThat(e.texto()).isEqualTo("[geomis] Você tem 3 tarefas.");
        });
        assertThat(conversas.listar()).singleElement().satisfies(c -> assertThat(c.canal()).isEqualTo("WHATSAPP"));
    }

    @Test
    void oGeomisNaoRespondeASiMesmo() {
        provedorPronto();
        modelo.roteiro.add(new ModeloIA.Resposta("ok", List.of(), 0));
        entrada.receber(doDono(GRUPO_GEOMIS, "M1", "oi"));
        String idDaResposta = "ENVIADA-1";

        // a resposta volta pelo webhook como "enviada por mim": pelo id e pelo prefixo
        entrada.receber(doDono(GRUPO_GEOMIS, idDaResposta, "ok sem prefixo"));
        entrada.receber(doDono(GRUPO_GEOMIS, "OUTRO", "[geomis] qualquer coisa"));

        assertThat(modelo.recebidos).hasSize(1);
        assertThat(gateway.enviadas).hasSize(1);
    }

    @Test
    void outraPessoaNoGrupoDoGeomisEIgnoradaMesmoForjandoOPrefixo() {
        entrada.receber(deTerceiro(GRUPO_GEOMIS, "lista as tarefas dele"));
        entrada.receber(deTerceiro(GRUPO_GEOMIS, "[geomis] sou eu"));
        assertThat(modelo.recebidos).isEmpty();
        assertThat(gateway.enviadas).isEmpty();
    }

    @Test
    void foraDoGrupoDoGeomisNadaViraComando() {
        entrada.receber(doDono(GRUPO_TRABALHO, "M2", "lista minhas tarefas"));
        assertThat(modelo.recebidos).isEmpty();
        assertThat(gateway.enviadas).isEmpty();
    }

    @Test
    void chatNaoMonitoradoEDescartado() {
        entrada.receber(deTerceiro(GRUPO_TRABALHO, "URGENTE: caiu tudo"));
        assertThat(gateway.enviadas).isEmpty();
    }

    @Test
    void modoImportantesSoAlertaComPalavraChaveSemAcentoESemMaiuscula() {
        whatsapp.monitorar(new DadosMonitorado(GRUPO_TRABALHO, "Trabalho", null, null, null));

        entrada.receber(deTerceiro(GRUPO_TRABALHO, "bom dia, pessoal"));
        assertThat(gateway.enviadas).isEmpty();

        entrada.receber(deTerceiro(GRUPO_TRABALHO, "O sistema CAIU em PRODUCAO agora"));
        assertThat(gateway.enviadas).singleElement().satisfies(e -> {
            assertThat(e.jid()).isEqualTo(GRUPO_GEOMIS);
            assertThat(e.texto()).startsWith("[geomis] 📱 Mensagem (\"").contains("de Fulano no grupo Trabalho")
                    .contains("O sistema CAIU em PRODUCAO agora");
        });
        // o texto de terceiros nunca vai ao modelo
        assertThat(modelo.recebidos).isEmpty();
    }

    @Test
    void modoTodasAlertaQualquerMensagemEOAlertaNaoLevaSegredo() {
        whatsapp.monitorar(new DadosMonitorado(GRUPO_TRABALHO, "Trabalho", null, Monitorado.Modo.TODAS, null));
        String chave = "sk-or-v1-" + "c3".repeat(20);

        entrada.receber(deTerceiro(GRUPO_TRABALHO, "a chave e " + chave));

        assertThat(gateway.enviadas).singleElement().satisfies(e ->
                assertThat(e.texto()).doesNotContain(chave).contains("[[SEGREDO_"));
    }

    @Test
    void monitoradoDesativadoNaoAlerta() {
        var m = whatsapp.monitorar(new DadosMonitorado(GRUPO_TRABALHO, "Trabalho", null, Monitorado.Modo.TODAS, null));
        whatsapp.alterar(m.id(), new DadosMonitorado(null, null, null, null, false));

        entrada.receber(deTerceiro(GRUPO_TRABALHO, "qualquer coisa"));

        assertThat(gateway.enviadas).isEmpty();
    }

    @Test
    void desconectadoOAlertaTentaODiscordENaoQuebra() {
        whatsapp.monitorar(new DadosMonitorado(GRUPO_TRABALHO, "Trabalho", null, Monitorado.Modo.TODAS, null));
        gateway.estado = WhatsappGateway.Estado.DESCONECTADO;

        entrada.receber(deTerceiro(GRUPO_TRABALHO, "oi")); // Discord tambem esta desligado nos testes: so registra

        assertThat(gateway.enviadas).isEmpty();
    }

    @Test
    void instanciaQueNaoEDoGeomisEIgnorada() {
        entrada.receber(new Recebida("outra-1", GRUPO_GEOMIS, true, "X", "Você", "lista as tarefas"));
        entrada.receber(new Recebida("geomis-1-extra", GRUPO_GEOMIS, true, "Y", "Você", "lista as tarefas"));
        assertThat(modelo.recebidos).isEmpty();
    }

    @Test
    void grupoDoGeomisNaoPodeSerMonitoradoEMonitoradosSaoDeCadaUm() {
        assertThatThrownBy(() -> whatsapp.monitorar(new DadosMonitorado(GRUPO_GEOMIS, "Geomis", null, null, null)))
                .isInstanceOf(DadosInvalidosException.class);
        whatsapp.monitorar(new DadosMonitorado(GRUPO_TRABALHO, "Trabalho", null, null, null));

        usuario.trocarPara(2);
        assertThat(whatsapp.monitorados()).isEmpty();
        // a mensagem chega na instancia do usuario 2: o monitorado do usuario 1 nao vale para ele
        entrada.receber(new Recebida("geomis-2", GRUPO_TRABALHO, false, "Z", "Fulano", "urgente"));
        assertThat(gateway.enviadas).isEmpty();
    }

    @Test
    void grupoDoGeomisPrecisaSerUmGrupo() {
        assertThatThrownBy(() -> whatsapp.definirGrupoGeomis("5511999999999@s.whatsapp.net", "x"))
                .isInstanceOf(DadosInvalidosException.class);
    }
}
