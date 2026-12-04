package dev.api.acesso.infra.persistence;

import dev.api.acesso.core.domain.EscadaDeEspera;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Espelho da tabela {@code escada_tentativas}. */
@Entity
@Table(name = "escada_tentativas")
class EscadaEntity {
    @Id
    private String chave;
    @Column(name = "erros_seguidos")
    private int errosSeguidos;
    @Column(name = "espera_ate")
    private Instant esperaAte;
    @Column(name = "alerta_enviado_em")
    private Instant alertaEnviadoEm;
    @Column(name = "atualizado_em")
    private Instant atualizadoEm;

    protected EscadaEntity() { }

    static EscadaEntity de(EscadaDeEspera e, Instant agora) {
        EscadaEntity x = new EscadaEntity();
        x.chave = e.chave();
        x.errosSeguidos = e.errosSeguidos();
        x.esperaAte = e.esperaAte();
        x.alertaEnviadoEm = e.alertaEnviadoEm();
        x.atualizadoEm = agora;
        return x;
    }

    EscadaDeEspera paraDominio() {
        return new EscadaDeEspera(chave, errosSeguidos, esperaAte, alertaEnviadoEm);
    }
}
