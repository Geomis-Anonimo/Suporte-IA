package dev.api.agente.infra.persistence;

import dev.api.agente.core.domain.ProvedorIA;
import dev.api.agente.core.domain.TipoProvedor;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Espelho da tabela {@code provedor_ia}. A chave cifrada so e lida/gravada por consultas proprias
 * ({@link ProvedorJpaRepository#chaveCifrada}, {@link ProvedorJpaRepository#gravarChave}): o dominio nunca a carrega.
 */
@Entity
@Table(name = "provedor_ia")
class ProvedorEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    /** Dono (vem sempre do usuario da sessao, nunca da requisicao). */
    @Column(name = "usuario_id")
    private long usuarioId;
    @Enumerated(EnumType.STRING)
    private TipoProvedor tipo;
    private String nome;
    @Column(name = "url_base")
    private String urlBase;
    private String modelo;
    @Column(name = "chave_cifrada", insertable = false, updatable = false)
    private byte[] chaveCifrada;
    @Column(name = "chave_final", insertable = false, updatable = false)
    private String chaveFinal;
    @Column(name = "limite_chamadas_dia")
    private Integer limiteChamadasDia;
    @Column(name = "ultimo_teste_em", insertable = false, updatable = false)
    private Instant ultimoTesteEm;
    @Column(name = "ultimo_teste_ok", insertable = false, updatable = false)
    private Boolean ultimoTesteOk;
    @Column(name = "criado_em")
    private Instant criadoEm;
    @Column(name = "atualizado_em")
    private Instant atualizadoEm;

    protected ProvedorEntity() { }

    static ProvedorEntity de(ProvedorIA p, long usuarioId) {
        ProvedorEntity e = new ProvedorEntity();
        e.id = p.id();
        e.usuarioId = usuarioId;
        e.tipo = p.tipo();
        e.nome = p.nome();
        e.urlBase = p.urlBase();
        e.modelo = p.modelo();
        e.limiteChamadasDia = p.limiteChamadasDia();
        e.criadoEm = p.criadoEm();
        e.atualizadoEm = p.atualizadoEm();
        return e;
    }

    ProvedorIA paraDominio() {
        return new ProvedorIA(id, tipo, nome, urlBase, modelo, chaveFinal, limiteChamadasDia, ultimoTesteEm, ultimoTesteOk,
                criadoEm, atualizadoEm);
    }
}
