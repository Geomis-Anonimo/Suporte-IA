package dev.api.docs.core.application;

import dev.api.docs.core.application.port.AnexoRepository;
import dev.api.docs.core.application.port.DocumentoRepository;
import dev.api.docs.core.domain.Anexo;
import dev.api.docs.core.domain.TipoAnexo;
import dev.api.shared.core.ConflitoException;
import dev.api.shared.core.DadosInvalidosException;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.seguranca.DetectorDeSegredos;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

/** Anexos das notas: valida nome, tipo real do arquivo, tamanho e segredos (nos de texto). */
public class AnexoService {

    /** Metadados + bytes, para o download. */
    public record Arquivo(Anexo anexo, byte[] dados) { }

    private final AnexoRepository anexos;
    private final DocumentoRepository documentos;
    private final RelogioPort relogio;
    private final DetectorDeSegredos detector;

    public AnexoService(AnexoRepository anexos, DocumentoRepository documentos, RelogioPort relogio,
                        DetectorDeSegredos detector) {
        this.anexos = anexos;
        this.documentos = documentos;
        this.relogio = relogio;
        this.detector = detector;
    }

    public Anexo anexar(long documentoId, String nome, byte[] dados) {
        return anexar(documentoId, nome, dados, relogio.agora());
    }

    /** Anexa com uma data especifica (usado pelo importador, com a data do arquivo). */
    public Anexo anexar(long documentoId, String nome, byte[] dados, Instant quando) {
        var documento = documentos.buscarPorId(documentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Nota " + documentoId + " nao encontrada"));
        if (documento.naLixeira()) throw new ConflitoException("A nota " + documentoId + " esta na lixeira");
        Anexo.validarNome(nome);
        if (dados == null || dados.length == 0) throw new DadosInvalidosException("arquivo vazio");
        if (dados.length > Anexo.MAX_BYTES) throw new DadosInvalidosException("arquivo passa de 15 MB");
        TipoAnexo tipo = TipoAnexo.daExtensao(nome);
        if (!tipo.conteudoConfere(dados))
            throw new DadosInvalidosException("o conteudo de " + nome + " nao confere com a extensao");
        if (tipo.ehTexto()) {
            var achados = detector.detectar(new String(dados, StandardCharsets.UTF_8));
            if (!achados.isEmpty())
                throw new DadosInvalidosException("O anexo parece ter um segredo (" + DetectorDeSegredos.descrever(achados)
                        + "). Remova antes de anexar.");
        }
        if (anexos.existeNome(documentoId, nome))
            throw new ConflitoException("A nota " + documentoId + " ja tem um anexo chamado " + nome);
        var anexo = new Anexo(null, documentoId, nome, tipo.tipoConteudo(), dados.length, sha256(dados), quando);
        return anexos.inserir(anexo, dados);
    }

    public List<Anexo> listar(long documentoId) {
        if (documentos.buscarPorId(documentoId).isEmpty())
            throw new RecursoNaoEncontradoException("Nota " + documentoId + " nao encontrada");
        return anexos.listar(documentoId);
    }

    public Arquivo baixar(long id) {
        Anexo anexo = anexos.buscar(id).orElseThrow(() -> naoEncontrado(id));
        return new Arquivo(anexo, anexos.dados(id).orElseThrow(() -> naoEncontrado(id)));
    }

    public void remover(long id) {
        if (!anexos.remover(id)) throw naoEncontrado(id);
    }

    private static RecursoNaoEncontradoException naoEncontrado(long id) {
        return new RecursoNaoEncontradoException("Anexo " + id + " nao encontrado");
    }

    private static String sha256(byte[] dados) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(dados));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponivel", e);
        }
    }
}
