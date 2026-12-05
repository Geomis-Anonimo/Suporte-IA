package dev.api.lembretes.infra.persistence;

import dev.api.lembretes.core.domain.Lembrete;
import dev.api.lembretes.core.domain.Participante;
import dev.api.lembretes.core.domain.Recorrencia;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Espelho da tabela {@code lembrete}. So existe na infra: o core continua usando o record {@link Lembrete}.
 * A conversao fica toda aqui ({@link #de} e {@link #paraDominio}).
 */
@Entity
@Table(name = "lembrete")
class LembreteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Dono (vem sempre do usuario da sessao, nunca da requisicao). */
    @Column(name = "usuario_id")
    private long usuarioId;
    private String titulo;
    private String descricao;
    private String mensagem;

    @Column(name = "rec_tipo")
    private String recTipo;
    @Column(name = "rec_data_hora")
    private LocalDateTime recDataHora;
    @Column(name = "rec_hora")
    private LocalTime recHora;
    @Column(name = "rec_dia_semana")
    private String recDiaSemana;
    @Column(name = "rec_dia_mes")
    private Integer recDiaMes;

    @Column(name = "antecedencia_min")
    private int antecedenciaMin;
    @Column(name = "contexto_md")
    private String contextoMd;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<Participante> participantes;

    @Column(name = "proxima_ocorrencia")
    private Instant proximaOcorrencia;
    /** Calculado pelo dominio (ocorrencia - antecedencia); gravado para o agendador consultar por indice. */
    @Column(name = "proximo_disparo")
    private Instant proximoDisparo;
    private boolean ativo;
    @Column(name = "criado_em")
    private Instant criadoEm;

    protected LembreteEntity() { }

    static LembreteEntity de(Lembrete l, long usuarioId) {
        LembreteEntity e = new LembreteEntity();
        e.id = l.id();
        e.usuarioId = usuarioId;
        e.titulo = l.titulo();
        e.descricao = l.descricao();
        e.mensagem = l.mensagem();
        e.gravarRecorrencia(l.recorrencia());
        e.antecedenciaMin = l.antecedenciaMin();
        e.contextoMd = l.contextoMd();
        e.participantes = l.participantes();
        e.proximaOcorrencia = l.proximaOcorrencia();
        e.proximoDisparo = l.proximoDisparo();
        e.ativo = l.ativo();
        e.criadoEm = l.criadoEm();
        return e;
    }

    long usuarioId() { return usuarioId; }

    Lembrete paraDominio() {
        return new Lembrete(id, titulo, descricao, mensagem, lerRecorrencia(), antecedenciaMin, contextoMd,
                participantes, proximaOcorrencia, ativo, criadoEm);
    }

    private void gravarRecorrencia(Recorrencia r) {
        if (r instanceof Recorrencia.Unica u) {
            recTipo = "UNICA";
            recDataHora = u.dataHora();
        } else if (r instanceof Recorrencia.Diaria d) {
            recTipo = "DIARIA";
            recHora = d.hora();
        } else if (r instanceof Recorrencia.Semanal s) {
            recTipo = "SEMANAL";
            recHora = s.hora();
            recDiaSemana = s.diaSemana().name();
        } else if (r instanceof Recorrencia.Mensal m) {
            recTipo = "MENSAL";
            recHora = m.hora();
            recDiaMes = m.diaMes();
        } else {
            throw new IllegalStateException("recorrencia desconhecida: " + r);
        }
    }

    private Recorrencia lerRecorrencia() {
        return switch (recTipo) {
            case "UNICA" -> new Recorrencia.Unica(recDataHora);
            case "DIARIA" -> new Recorrencia.Diaria(recHora);
            case "SEMANAL" -> new Recorrencia.Semanal(DayOfWeek.valueOf(recDiaSemana), recHora);
            case "MENSAL" -> new Recorrencia.Mensal(recDiaMes, recHora);
            default -> throw new IllegalStateException("rec_tipo desconhecido: " + recTipo);
        };
    }
}
