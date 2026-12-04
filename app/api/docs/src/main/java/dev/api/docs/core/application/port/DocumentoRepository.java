package dev.api.docs.core.application.port;

import dev.api.docs.core.domain.Documento;
import dev.api.docs.core.domain.ResumoDocumento;
import dev.api.docs.core.domain.TipoDocumento;
import dev.api.docs.core.domain.VersaoDocumento;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface DocumentoRepository {

    /**
     * Filtros da listagem/busca (so notas fora da lixeira). Campos nulos nao filtram.
     *
     * @param busca texto livre; com ele, a ordem e por relevancia e cada item traz o trecho destacado
     */
    record Filtro(String busca, String squad, String projeto, TipoDocumento tipo, String tag, int limite, int offset) { }

    /** Grava uma nota nova e devolve com id. */
    Documento inserir(Documento nova);

    /**
     * Guarda {@code anterior} no historico e grava {@code editada}, numa transacao so.
     * Se outra edicao gravou antes (a versao do banco nao e mais a de {@code anterior}), falha com conflito.
     */
    Documento atualizar(Documento anterior, Documento editada);

    /** Poe na lixeira ({@code quando} preenchido) ou tira dela ({@code null}). */
    void definirExclusao(long id, Instant quando);

    Optional<Documento> buscarPorId(long id);

    Optional<Documento> buscarPorCaminho(String caminho);

    boolean existeCaminho(String caminho);

    List<ResumoDocumento> buscar(Filtro filtro);

    /** Todas as notas fora da lixeira, por caminho (arvore e exportacao). */
    List<ResumoDocumento> listarAtivos();

    /** Notas na lixeira, as excluidas mais recentemente primeiro. */
    List<ResumoDocumento> listarLixeira();

    /** Historico, da versao mais nova para a mais antiga. */
    List<VersaoDocumento> versoes(long documentoId);

    Optional<VersaoDocumento> versao(long documentoId, int versao);
}
