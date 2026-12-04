package dev.api.agente.infra.persistence;

import dev.api.agente.core.application.port.ModeloIA.ChamadaFerramenta;
import dev.api.agente.core.application.port.ModeloIA.Mensagem;
import dev.api.agente.core.application.port.ModeloIA.Papel;
import dev.api.agente.core.domain.MensagemGravada;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Espelho da tabela {@code mensagem} (o dono e o da conversa, conferido pelo adaptador). */
@Entity
@Table(name = "mensagem")
class MensagemEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "conversa_id")
    private long conversaId;
    @Enumerated(EnumType.STRING)
    private Papel papel;
    private String texto;
    @JdbcTypeCode(SqlTypes.JSON)
    private List<ChamadaFerramenta> chamadas;
    @Column(name = "id_chamada")
    private String idChamada;
    @Column(name = "nome_ferramenta")
    private String nomeFerramenta;
    @Column(name = "criada_em")
    private Instant criadaEm;

    protected MensagemEntity() { }

    static MensagemEntity de(long conversaId, Mensagem m, Instant quando) {
        MensagemEntity e = new MensagemEntity();
        e.conversaId = conversaId;
        e.papel = m.papel();
        e.texto = m.texto();
        e.chamadas = m.chamadas();
        e.idChamada = m.idChamada();
        e.nomeFerramenta = m.nomeFerramenta();
        e.criadaEm = quando;
        return e;
    }

    MensagemGravada paraDominio() {
        return new MensagemGravada(id, new Mensagem(papel, texto, chamadas, idChamada, nomeFerramenta), criadaEm);
    }
}
