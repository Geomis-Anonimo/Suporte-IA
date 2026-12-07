package dev.api.agente.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.api.agente.core.application.port.CifraPort.CifraIndisponivelException;
import dev.api.agente.core.domain.ProvedorIA;
import dev.api.agente.core.domain.TipoProvedor;
import dev.api.agente.infra.ia.CifraAesGcm;
import dev.api.agente.infra.ia.VerificadorDns;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CifraEEnderecoTest {
    private static final String CHAVE = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());
    private static final String OUTRA = Base64.getEncoder().encodeToString("fedcba9876543210fedcba9876543210".getBytes());

    @Test
    void cifraComIvNovoACadaVezESoDecifraNoMesmoContextoEComAMesmaChave() {
        CifraAesGcm cifra = new CifraAesGcm(CHAVE);
        byte[] a = cifra.cifrar("sk-or-segredo", "usuario:1");
        byte[] b = cifra.cifrar("sk-or-segredo", "usuario:1");

        assertThat(a).isNotEqualTo(b);
        assertThat(new String(a, StandardCharsets.ISO_8859_1)).doesNotContain("sk-or-segredo");
        assertThat(cifra.decifrar(a, "usuario:1")).isEqualTo("sk-or-segredo");
        assertThatThrownBy(() -> cifra.decifrar(a, "usuario:2")).hasMessageContaining("Nao foi possivel decifrar");
        assertThatThrownBy(() -> new CifraAesGcm(OUTRA).decifrar(a, "usuario:1")).hasMessageContaining("Nao foi possivel decifrar");
    }

    @Test
    void semChaveMestraOAgenteFicaDesligado() {
        CifraAesGcm cifra = new CifraAesGcm("");
        assertThat(cifra.disponivel()).isFalse();
        assertThatThrownBy(() -> cifra.cifrar("x", "usuario:1")).isInstanceOf(CifraIndisponivelException.class);
        assertThatThrownBy(() -> new CifraAesGcm(Base64.getEncoder().encodeToString(new byte[16]))).hasMessageContaining("32 bytes");
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://127.0.0.1/v1", "https://localhost/v1", "https://10.1.2.3/v1", "https://192.168.0.10/v1",
            "https://172.16.5.5/v1", "https://169.254.169.254/v1", "https://100.64.0.1/v1", "https://[::1]/v1", "https://[fd00::1]/v1",
            "https://0.0.0.0/v1"})
    void enderecoQueApontaParaRedeInternaERecusado(String url) {
        assertThatThrownBy(() -> new VerificadorDns().verificar(url)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void enderecoPublicoPassa() {
        new VerificadorDns().verificar("https://8.8.8.8/v1");
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://api.exemplo.com/v1", "https://usuario:senha@api.exemplo.com/v1", "https://api.exemplo.com/v1?x=1",
            "ftp://api.exemplo.com", "https:///v1", "nao e url"})
    void formatoDeEnderecoInvalidoERecusado(String url) {
        assertThatThrownBy(() -> new ProvedorIA(null, TipoProvedor.PERSONALIZADO, "x", url, "m", null, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void openRouterTemEnderecoFixo() {
        var p = new ProvedorIA(null, TipoProvedor.OPENROUTER, "OR", "https://outro.exemplo/v1", null, null, null, null, null, null, null);
        assertThat(p.urlBase()).isEqualTo(TipoProvedor.OPENROUTER.urlFixa());
    }
}
