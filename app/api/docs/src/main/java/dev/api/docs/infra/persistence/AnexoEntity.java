package dev.api.docs.infra.persistence;

import dev.api.docs.core.domain.Anexo;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Espelho da tabela {@code anexo}. Os bytes ({@code dados}) so sao lidos no download
 * ({@link AnexoJpaRepository#dados}); listas usam a projecao {@link AnexoJpaRepository.AnexoView}.
 */
@Entity
@Table(name = "anexo")
class AnexoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Dono (o mesmo da nota). */
    @Column(name = "usuario_id")
    private long usuarioId;
    @Column(name = "documento_id")
    private long documentoId;
    private String nome;
    @Column(name = "tipo_conteudo")
    private String tipoConteudo;
    private int tamanho;
    private String sha256;
    private byte[] dados;
    @Column(name = "criado_em")
    private Instant criadoEm;

    protected AnexoEntity() { }

    static AnexoEntity de(Anexo a, byte[] dados, long usuarioId) {
        AnexoEntity e = new AnexoEntity();
        e.usuarioId = usuarioId;
        e.documentoId = a.documentoId();
        e.nome = a.nome();
        e.tipoConteudo = a.tipoConteudo();
        e.tamanho = a.tamanho();
        e.sha256 = a.sha256();
        e.dados = dados;
        e.criadoEm = a.criadoEm();
        return e;
    }

    Anexo paraDominio() {
        return new Anexo(id, documentoId, nome, tipoConteudo, tamanho, sha256, criadoEm);
    }
}
