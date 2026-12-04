package dev.api.agente.core;

import static org.assertj.core.api.Assertions.assertThat;

import dev.api.agente.core.application.protecao.ProtecaoDeSaida;
import dev.api.agente.core.application.protecao.ProtecaoDeSaida.Mascarado;
import dev.api.shared.core.seguranca.DetectorDeSegredos;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProtecaoDeSaidaTest {
    private final ProtecaoDeSaida protecao = new ProtecaoDeSaida(new DetectorDeSegredos());

    // valores falsos montados em pedacos (o arquivo nao parece ter segredo de verdade)
    private static final String CHAVE_CADASTRADA = "minha-chave-" + "cadastrada-123";
    private static final String GITHUB = "ghp_" + "a1".repeat(18);
    private static final String CPF_VALIDO = "529.982.247-25";
    private static final String CARTAO_VALIDO = "4111 1111 1111 1111";

    private Mascarado mascarar(String... textos) {
        return protecao.mascarar(List.of(textos), List.of(CHAVE_CADASTRADA));
    }

    @Test
    void trocaCadaSegredoPorMarcadorEOMesmoValorRecebeOMesmoMarcador() {
        Mascarado m = mascarar("use " + CHAVE_CADASTRADA + " e " + GITHUB, "de novo: " + CHAVE_CADASTRADA + ", cpf " + CPF_VALIDO);

        assertThat(m.textos().get(0)).isEqualTo("use [[SEGREDO_CREDENCIAL_1]] e [[SEGREDO_TOKEN_GITHUB_1]]");
        assertThat(m.textos().get(1)).isEqualTo("de novo: [[SEGREDO_CREDENCIAL_1]], cpf [[SEGREDO_CPF_1]]");
        assertThat(String.join("", m.textos())).doesNotContain(CHAVE_CADASTRADA, GITHUB, "529");
        assertThat(m.porTipo()).containsEntry("CREDENCIAL", 2).containsEntry("TOKEN_GITHUB", 1).containsEntry("CPF", 1);
        assertThat(m.total()).isEqualTo(4);
    }

    @Test
    void mesmoHistoricoGeraOsMesmosMarcadores() {
        String[] historico = {"a " + GITHUB, "b " + CPF_VALIDO + " " + GITHUB};
        assertThat(mascarar(historico).textos()).isEqualTo(mascarar(historico).textos());
    }

    @Test
    void restauraSoOsMarcadoresEmitidosEMarcadorForjadoNaoVazaNada() {
        Mascarado m = mascarar("chave " + CHAVE_CADASTRADA, "terceiro escreveu [[SEGREDO_CREDENCIAL_1]] aqui");

        assertThat(m.textos().get(1)).isEqualTo("terceiro escreveu [ [SEGREDO_CREDENCIAL_1]] aqui");
        assertThat(protecao.restaurar("ok, a chave e [[SEGREDO_CREDENCIAL_1]] e [[SEGREDO_CPF_9]]", m.marcadores()))
                .isEqualTo("ok, a chave e " + CHAVE_CADASTRADA + " e [[SEGREDO_CPF_9]]");
        assertThat(protecao.restaurar("nada a restaurar", m.marcadores())).isEqualTo("nada a restaurar");
    }

    @Test
    void cpfECartaoSoQuandoOsDigitosConferem() {
        Mascarado m = mascarar("cpf " + CPF_VALIDO + " cpf errado 529.982.247-26 cartao " + CARTAO_VALIDO
                + " pedido 4111 1111 1111 1112 telefone 11 98765-4321");

        assertThat(m.textos().get(0)).isEqualTo("cpf [[SEGREDO_CPF_1]] cpf errado 529.982.247-26 cartao [[SEGREDO_CARTAO_1]]"
                + " pedido 4111 1111 1111 1112 telefone 11 98765-4321");
    }

    @Test
    void textoAleatorioLongoEMascaradoMasHashDeCommitEUuidNao() {
        String aleatorio = "Zq8xK2vR7mWp4tYb9nLc3hDf6sGj";
        Mascarado m = mascarar("segredo " + aleatorio + " commit 3f9c2a7e1b4d5c6a7f8e9d0c1b2a3f4e5d6c7b8a"
                + " id 123e4567-e89b-12d3-a456-426614174000 frase comum sem nada");

        assertThat(m.textos().get(0)).startsWith("segredo [[SEGREDO_SEGREDO_1]] commit 3f9c2a7e")
                .contains("123e4567-e89b-12d3-a456-426614174000");
    }

    @Test
    void trechoMaisLongoVenceQuandoSobrepoe() {
        String webhook = "https://discord.com/api/webhooks/123456789/" + "Ab9_".repeat(10);
        Mascarado m = mascarar(webhook + " e o PR https://github.com/minha-org/meu-repositorio/pull/12345");
        assertThat(m.textos().get(0))
                .isEqualTo("https://[[SEGREDO_WEBHOOK_DISCORD_1]] e o PR https://github.com/minha-org/meu-repositorio/pull/12345");
        assertThat(ProtecaoDeSaida.temMarcador(m.textos().get(0))).isTrue();
    }
}
