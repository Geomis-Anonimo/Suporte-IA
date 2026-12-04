package dev.api.docs.infra.persistence;

import dev.api.docs.core.domain.TipoDocumento;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface DocumentoJpaRepository extends JpaRepository<DocumentoEntity, Long> {

    /** Nota sem o conteudo (listas e arvore): o Spring Data so busca estas colunas. */
    interface ResumoView {
        Long getId();

        String getCaminho();

        TipoDocumento getTipo();

        String getSquad();

        String getProjeto();

        String getTitulo();

        LocalDate getData();

        List<String> getTags();

        Instant getAtualizadoEm();

        Instant getExcluidoEm();
    }

    /** Resultado da busca: so o id, na ordem certa, e o trecho destacado. */
    interface IdTrecho {
        Long getId();

        String getTrecho();
    }

    Optional<DocumentoEntity> findByCaminho(String caminho);

    boolean existsByCaminho(String caminho);

    /** Trava a linha ate o fim da transacao: duas edicoes da mesma nota nunca se cruzam. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from DocumentoEntity d where d.id = :id")
    Optional<DocumentoEntity> travarPorId(long id);

    List<ResumoView> findByIdIn(Collection<Long> ids);

    List<ResumoView> findByExcluidoEmIsNullOrderByCaminho();

    List<ResumoView> findByExcluidoEmIsNotNullOrderByExcluidoEmDesc();

    @Modifying
    @Transactional
    @Query("update DocumentoEntity d set d.excluidoEm = :quando where d.id = :id")
    int definirExclusao(long id, Instant quando);

    /**
     * Busca de texto em portugues sem acento (indice GIN idx_documento_busca), por relevancia.
     * O trecho (ts_headline, que e caro) so e calculado para a pagina pedida.
     * Todos os valores entram como parametro; nada e concatenado no SQL.
     */
    @Query(nativeQuery = true, value = """
            SELECT r.id AS id,
                   ts_headline('portugues_sem_acento', r.conteudo_md,
                               websearch_to_tsquery('portugues_sem_acento', :busca),
                               'MaxFragments=2, MinWords=5, MaxWords=20, FragmentDelimiter=" ... ", StartSel=**, StopSel=**')
                     AS trecho
            FROM (
              SELECT d.id, d.conteudo_md,
                     ts_rank_cd(d.busca, websearch_to_tsquery('portugues_sem_acento', :busca)) AS relevancia
              FROM documento d
              WHERE d.excluido_em IS NULL
                AND d.busca @@ websearch_to_tsquery('portugues_sem_acento', :busca)
                AND (CAST(:squad AS text) IS NULL OR d.squad = :squad)
                AND (CAST(:projeto AS text) IS NULL OR d.projeto = :projeto)
                AND (CAST(:tipo AS text) IS NULL OR d.tipo = :tipo)
                AND (CAST(:tag AS text) IS NULL OR d.tags @> jsonb_build_array(CAST(:tag AS text)))
              ORDER BY relevancia DESC, d.id
              LIMIT :limite OFFSET :offset
            ) r
            ORDER BY r.relevancia DESC, r.id""")
    List<IdTrecho> buscarTexto(String busca, String squad, String projeto, String tipo, String tag, int limite, int offset);

    /** Listagem sem texto: mais recentes primeiro (data do nome do arquivo; sem data, por ultimo). */
    @Query(nativeQuery = true, value = """
            SELECT d.id AS id, CAST(NULL AS text) AS trecho
            FROM documento d
            WHERE d.excluido_em IS NULL
              AND (CAST(:squad AS text) IS NULL OR d.squad = :squad)
              AND (CAST(:projeto AS text) IS NULL OR d.projeto = :projeto)
              AND (CAST(:tipo AS text) IS NULL OR d.tipo = :tipo)
              AND (CAST(:tag AS text) IS NULL OR d.tags @> jsonb_build_array(CAST(:tag AS text)))
            ORDER BY d.data DESC NULLS LAST, d.id DESC
            LIMIT :limite OFFSET :offset""")
    List<IdTrecho> listar(String squad, String projeto, String tipo, String tag, int limite, int offset);
}
