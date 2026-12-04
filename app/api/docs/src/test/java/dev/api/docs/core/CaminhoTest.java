package dev.api.docs.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.api.docs.core.domain.Caminho;
import dev.api.docs.core.domain.TipoDocumento;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CaminhoTest {

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            "guardian/dailies/2026-11-16-daily.md,                          DAILY,       guardian, -,         2026-11-16",
            "guardian/dailies/README.md,                                    NOTA,        guardian, -,         -",
            "guardian/projects/mercado-pago/README.md,                      README,      guardian, mercado-pago, -",
            "guardian/projects/mercado-pago/reunioes/2026-11-20-virada.md,  ATA,         guardian, mercado-pago, 2026-11-20",
            "tela-web/projects/backoffice/retencao/reunioes/2026-11-10-x.md, ATA,        tela-web, backoffice, 2026-11-10",
            "tela-web/projects/backoffice/retencao/README.md,               NOTA,        tela-web, backoffice, -",
            "guardian/projects/mercado-pago/fluxo-cancelamento.md,          FLUXO,       guardian, mercado-pago, -",
            "tela-web/alinhamento/2026-11-05-gerencia.md,                   ALINHAMENTO, tela-web, -,         2026-11-05",
            "guardian/infra/acessos.md,                                     NOTA,        guardian, -,         -",
            "README.md,                                                     NOTA,        -,        -,         -",
            "guardian/dailies/2026-13-45-daily.md,                          NOTA,        guardian, -,         -"
    })
    void deduzTipoSquadProjetoEDataDoCaminho(String valor, TipoDocumento tipo, String squad, String projeto, String data) {
        Caminho c = Caminho.de(valor);

        assertThat(c.tipo()).isEqualTo(tipo);
        assertThat(c.squad()).isEqualTo(squad);
        assertThat(c.projeto()).isEqualTo(projeto);
        assertThat(c.data()).isEqualTo(data == null ? null : LocalDate.parse(data));
    }

    @ParameterizedTest
    @ValueSource(strings = {"../segredo.md", "guardian/../x.md", "/guardian/x.md", "guardian//x.md", "guardian/.oculto/x.md",
            "guardian/x.txt", "guardian/com espaco.md", "guardian/acentuação.md", "guardian/x.md/", " "})
    void recusaCaminhoForaDoPadrao(String valor) {
        assertThatThrownBy(() -> Caminho.de(valor)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anexosFicamNaPastaDoProjetoOuNaPastaDaNota() {
        assertThat(Caminho.de("guardian/projects/mp/reunioes/2026-11-20-x.md").pastaDeAnexos())
                .isEqualTo("guardian/projects/mp/anexos");
        assertThat(Caminho.de("guardian/infra/acessos.md").pastaDeAnexos()).isEqualTo("guardian/infra/anexos");
        assertThat(Caminho.de("README.md").pastaDeAnexos()).isEqualTo("anexos");
    }
}
