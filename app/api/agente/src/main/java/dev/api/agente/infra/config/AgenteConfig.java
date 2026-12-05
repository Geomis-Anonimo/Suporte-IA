package dev.api.agente.infra.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.api.agente.core.application.AtendimentoDiscord;
import dev.api.agente.core.application.CanalWhatsapp;
import dev.api.agente.core.application.ConversaPorCanal;
import dev.api.agente.core.application.EntradaWhatsapp;
import dev.api.agente.core.application.NotificadorDosCanais;
import dev.api.agente.core.application.WhatsappService;
import dev.api.agente.infra.persistence.JpaWhatsappRepository;
import dev.api.agente.infra.persistence.MonitoradoJpaRepository;
import dev.api.agente.infra.persistence.WhatsappConfigJpaRepository;
import dev.api.agente.core.application.port.WhatsappGateway;
import dev.api.agente.infra.whatsapp.EvolutionHttp;
import dev.api.agente.infra.whatsapp.RecebedorWhatsapp;
import org.springframework.context.annotation.Primary;
import dev.api.agente.core.application.ConversaService;
import dev.api.agente.core.application.DiscordService;
import dev.api.agente.core.application.ModeloIAProtegido;
import dev.api.agente.infra.discord.BotDiscordJda;
import dev.api.agente.infra.persistence.DiscordVinculoJpaRepository;
import dev.api.agente.infra.persistence.JpaVinculoDiscordRepository;
import dev.api.shared.core.port.ComoUsuarioPort;
import org.springframework.beans.factory.ObjectProvider;
import dev.api.agente.core.application.port.ConversaRepository;
import dev.api.agente.core.application.port.ExecutorDeFerramentas;
import dev.api.agente.infra.ferramentas.FerramentasDaApi;
import dev.api.agente.infra.persistence.ConversaJpaRepository;
import dev.api.agente.infra.persistence.JpaConversaRepository;
import dev.api.agente.infra.persistence.MensagemJpaRepository;
import dev.api.agente.infra.jobs.LimpezaAgenteJob;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import dev.api.agente.core.application.ProvedorService;
import dev.api.agente.core.application.SegredosDoUsuario;
import dev.api.agente.core.application.port.CatalogoDeModelos;
import dev.api.agente.core.application.port.CifraPort;
import dev.api.agente.core.application.port.ModeloIA;
import dev.api.agente.core.application.port.VerificadorDeEndereco;
import dev.api.agente.core.application.protecao.ProtecaoDeSaida;
import dev.api.agente.infra.ia.CatalogoOpenRouter;
import dev.api.agente.infra.ia.CifraAesGcm;
import dev.api.agente.infra.ia.ModeloOpenAiCompativel;
import dev.api.agente.infra.ia.VerificadorDns;
import dev.api.agente.infra.persistence.JpaProvedorRepository;
import dev.api.agente.infra.persistence.ProvedorJpaRepository;
import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.port.UsuarioAtualPort;
import dev.api.shared.core.seguranca.DetectorDeSegredos;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Modulo agente: liga as portas aos adaptadores. O unico bean de {@link ModeloIA} e o {@link ModeloIAProtegido}; o
 * adaptador de verdade (Spring AI) e criado aqui dentro e nunca vira bean, entao nada no sistema fala com o modelo
 * sem passar pelo proxy de saida.
 */
@Configuration
public class AgenteConfig {

    @Bean
    JpaProvedorRepository provedorRepository(ProvedorJpaRepository jpa, UsuarioAtualPort usuario, RelogioPort relogio) {
        return new JpaProvedorRepository(jpa, usuario, relogio);
    }

    @Bean
    CifraPort cifra(@Value("${agente.chave-mestra:}") String chaveMestra) { return new CifraAesGcm(chaveMestra); }

    @Bean
    VerificadorDeEndereco verificadorDeEndereco() { return new VerificadorDns(); }

    @Bean
    SegredosDoUsuario segredosDoUsuario(JpaProvedorRepository repo, CifraPort cifra, UsuarioAtualPort usuario) {
        return new SegredosDoUsuario(repo, cifra, usuario);
    }

    @Bean
    ModeloIA modeloIA(SegredosDoUsuario segredos, JpaProvedorRepository uso, DetectorDeSegredos detector) {
        return new ModeloIAProtegido(new ModeloOpenAiCompativel(segredos), new ProtecaoDeSaida(detector), segredos, uso);
    }

    @Bean
    CatalogoDeModelos catalogoDeModelos(SegredosDoUsuario segredos) { return new CatalogoOpenRouter(segredos); }

    @Bean
    ConversaRepository conversaRepository(ConversaJpaRepository c, MensagemJpaRepository m, UsuarioAtualPort usuario) {
        return new JpaConversaRepository(c, m, usuario);
    }

    /** Ferramentas via rotas da propria api; o token de servico (quando exigido) e o mesmo do BFF. */
    @Bean
    ExecutorDeFerramentas executorDeFerramentas(ObjectMapper json, Environment ambiente,
                                                @Value("${acesso.servico-token:}") String servicoToken) {
        return new FerramentasDaApi(json, ambiente, servicoToken);
    }

    @Bean
    ConversaService conversaService(ConversaRepository conversas, ProvedorService provedores, ModeloIA modelo,
                                    ExecutorDeFerramentas ferramentas, RelogioPort relogio) {
        return new ConversaService(conversas, provedores, modelo, ferramentas, relogio);
    }

    // ---- Discord (E4)

    @Bean
    JpaVinculoDiscordRepository vinculoDiscordRepository(DiscordVinculoJpaRepository jpa, UsuarioAtualPort usuario) {
        return new JpaVinculoDiscordRepository(jpa, usuario);
    }

    /** O bot e tambem o notificador do sistema (avisos de lembrete e alertas por DM). */
    @Bean(initMethod = "ligar", destroyMethod = "desligar")
    BotDiscordJda botDiscord(@Value("${agente.discord.token:}") String token, ObjectProvider<AtendimentoDiscord> atendimento,
                             JpaVinculoDiscordRepository vinculos, DetectorDeSegredos detector) {
        return new BotDiscordJda(token, atendimento::getObject, vinculos, new ProtecaoDeSaida(detector));
    }

    @Bean
    DiscordService discordService(JpaVinculoDiscordRepository vinculos, BotDiscordJda bot, RelogioPort relogio) {
        return new DiscordService(vinculos, bot, relogio);
    }

    @Bean
    AtendimentoDiscord atendimentoDiscord(DiscordService discord, JpaVinculoDiscordRepository vinculos,
                                          ConversaPorCanal conversa) {
        return new AtendimentoDiscord(discord, vinculos, conversa);
    }

    /** Conversa vinda de Discord e WhatsApp: roda como o dono e mascara a resposta (o canal e um terceiro). */
    @Bean
    ConversaPorCanal conversaPorCanal(ComoUsuarioPort comoUsuario, ConversaService conversas, SegredosDoUsuario segredos,
                                      DetectorDeSegredos detector) {
        return new ConversaPorCanal(comoUsuario, conversas, segredos, new ProtecaoDeSaida(detector));
    }

    // ---- WhatsApp (E5)

    @Bean
    EvolutionHttp whatsappGateway(@Value("${agente.whatsapp.url:}") String url, @Value("${agente.whatsapp.chave:}") String chave,
                                  @Value("${agente.whatsapp.webhook-url:}") String webhookUrl,
                                  @Value("${agente.whatsapp.webhook-segredo:}") String webhookSegredo, ObjectMapper json) {
        return new EvolutionHttp(url, chave, webhookUrl, webhookSegredo, json);
    }

    @Bean
    JpaWhatsappRepository whatsappRepository(WhatsappConfigJpaRepository configs, MonitoradoJpaRepository monitorados,
                                             UsuarioAtualPort usuario) {
        return new JpaWhatsappRepository(configs, monitorados, usuario);
    }

    @Bean
    CanalWhatsapp canalWhatsapp(WhatsappGateway gateway, JpaWhatsappRepository repo, DetectorDeSegredos detector,
                                RelogioPort relogio) {
        return new CanalWhatsapp(gateway, repo, new ProtecaoDeSaida(detector), relogio::agora);
    }

    @Bean
    WhatsappService whatsappService(WhatsappGateway gateway, JpaWhatsappRepository repo, UsuarioAtualPort usuario,
                                    RelogioPort relogio) {
        return new WhatsappService(gateway, repo, usuario, relogio);
    }

    /** O notificador do sistema: grupo do Geomis no WhatsApp e, se nao der, DM do Discord. */
    @Bean
    @Primary
    NotificadorDosCanais notificador(CanalWhatsapp whatsapp, BotDiscordJda discord) {
        return new NotificadorDosCanais(whatsapp, discord);
    }

    @Bean
    EntradaWhatsapp entradaWhatsapp(JpaWhatsappRepository repo, CanalWhatsapp canal, ConversaPorCanal conversa,
                                    NotificadorDosCanais notificador) {
        return new EntradaWhatsapp(repo, canal, conversa, notificador);
    }

    @Bean(destroyMethod = "desligar")
    RecebedorWhatsapp recebedorWhatsapp(EntradaWhatsapp entrada) {
        return new RecebedorWhatsapp(entrada);
    }

    @Bean
    @ConditionalOnProperty(name = "agente.limpeza.ativa", havingValue = "true", matchIfMissing = true)
    LimpezaAgenteJob limpezaAgenteJob(ConversaJpaRepository conversas, ProvedorJpaRepository provedores, RelogioPort relogio) {
        return new LimpezaAgenteJob(conversas, provedores, relogio);
    }

    @Bean
    ProvedorService provedorService(JpaProvedorRepository repo, CifraPort cifra, VerificadorDeEndereco verificador,
                                    ModeloIA modelo, CatalogoDeModelos catalogo, UsuarioAtualPort usuario, RelogioPort relogio) {
        return new ProvedorService(repo, cifra, verificador, modelo, catalogo, repo, usuario, relogio);
    }
}
