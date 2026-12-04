package dev.api.docs.core.application;

import dev.api.docs.core.application.port.DocumentoRepository;
import dev.api.docs.core.domain.Caminho;
import dev.api.docs.core.domain.Documento;
import dev.api.docs.core.domain.ResumoDocumento;
import dev.api.docs.core.domain.TipoDocumento;
import dev.api.docs.core.domain.VersaoDocumento;
import dev.api.shared.core.ConflitoException;
import dev.api.shared.core.DadosInvalidosException;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.RelogioPort;
import dev.api.shared.core.seguranca.DetectorDeSegredos;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** Casos de uso das notas: criar, editar (com historico e controle de versao), lixeira, busca e arvore. */
public class DocumentoService {

    public static final int LIMITE_PADRAO = 20;
    public static final int LIMITE_MAXIMO = 100;

    /** Nota nova. {@code tags} pode ser nulo. */
    public record NovaNota(String caminho, String conteudoMd, List<String> tags) { }

    /**
     * Edicao. {@code versao} e a versao que quem edita leu: se a nota mudou desde entao, da conflito (409).
     * {@code caminho} e {@code tags} nulos mantem os atuais.
     */
    public record EdicaoNota(String caminho, String conteudoMd, List<String> tags, Integer versao) { }

    public record FiltroNotas(String busca, String squad, String projeto, TipoDocumento tipo, String tag,
                              Integer limite, Integer pagina) { }

    /** Arvore time -> projeto -> notas. Notas fora de projeto ficam em {@code notas} do time. */
    public record ArvoreSquad(String squad, List<ResumoDocumento> notas, List<ArvoreProjeto> projetos) { }

    public record ArvoreProjeto(String projeto, List<ResumoDocumento> notas) { }

    private final DocumentoRepository repo;
    private final RelogioPort relogio;
    private final DetectorDeSegredos detector;

    public DocumentoService(DocumentoRepository repo, RelogioPort relogio, DetectorDeSegredos detector) {
        this.repo = repo;
        this.relogio = relogio;
        this.detector = detector;
    }

    public Documento criar(NovaNota nota) {
        return criar(nota, relogio.agora());
    }

    /** Cria com uma data de criacao especifica (usado pelo importador, com a data do arquivo). */
    public Documento criar(NovaNota nota, Instant quando) {
        Caminho caminho = Caminho.de(nota.caminho());
        if (repo.existeCaminho(caminho.valor()))
            throw new ConflitoException("Ja existe uma nota em " + caminho.valor());
        recusarSegredos(nota.conteudoMd());
        return repo.inserir(Documento.nova(caminho, nota.conteudoMd(), nota.tags(), quando));
    }

    public Documento atualizar(long id, EdicaoNota edicao) {
        if (edicao.versao() == null) throw new DadosInvalidosException("versao e obrigatoria (a versao que voce leu)");
        Documento atual = obter(id);
        if (atual.naLixeira()) throw new ConflitoException("A nota " + id + " esta na lixeira; restaure antes de editar");
        if (atual.versao() != edicao.versao())
            throw new ConflitoException("A nota mudou desde que voce leu (versao atual " + atual.versao() + "); recarregue");
        Caminho caminho = edicao.caminho() == null ? atual.caminho() : Caminho.de(edicao.caminho());
        if (!caminho.valor().equals(atual.caminho().valor()) && repo.existeCaminho(caminho.valor()))
            throw new ConflitoException("Ja existe uma nota em " + caminho.valor());
        recusarSegredos(edicao.conteudoMd());
        List<String> tags = edicao.tags() == null ? atual.tags() : edicao.tags();
        return repo.atualizar(atual, atual.editada(caminho, edicao.conteudoMd(), tags, relogio.agora()));
    }

    /** Exclusao logica: a nota vai para a lixeira e pode ser restaurada. */
    public void excluir(long id) {
        if (!obter(id).naLixeira()) repo.definirExclusao(id, relogio.agora());
    }

    public Documento restaurar(long id) {
        if (obter(id).naLixeira()) repo.definirExclusao(id, null);
        return obter(id);
    }

    public Documento obter(long id) {
        return repo.buscarPorId(id).orElseThrow(() -> naoEncontrada("Nota " + id));
    }

    public Documento obterPorCaminho(String caminho) {
        return repo.buscarPorCaminho(Caminho.de(caminho).valor()).orElseThrow(() -> naoEncontrada("Nota " + caminho));
    }

    public boolean existe(String caminho) {
        return repo.existeCaminho(Caminho.de(caminho).valor());
    }

    public List<ResumoDocumento> buscar(FiltroNotas f) {
        int limite = f.limite() == null ? LIMITE_PADRAO : f.limite();
        int pagina = f.pagina() == null ? 0 : f.pagina();
        if (limite < 1 || limite > LIMITE_MAXIMO)
            throw new DadosInvalidosException("limite deve ficar entre 1 e " + LIMITE_MAXIMO);
        if (pagina < 0) throw new DadosInvalidosException("pagina nao pode ser negativa");
        String busca = f.busca() == null || f.busca().isBlank() ? null : f.busca().strip();
        if (busca != null && busca.length() > 200) throw new DadosInvalidosException("busca passa de 200 caracteres");
        return repo.buscar(new DocumentoRepository.Filtro(busca, vazioParaNulo(f.squad()), vazioParaNulo(f.projeto()),
                f.tipo(), vazioParaNulo(f.tag()), limite, Math.multiplyExact(pagina, limite)));
    }

    public List<ResumoDocumento> lixeira() {
        return repo.listarLixeira();
    }

    /** Todas as notas fora da lixeira, sem conteudo, por caminho. */
    public List<ResumoDocumento> ativas() {
        return repo.listarAtivos();
    }

    /** Substitui o antigo INDEX.md: todas as notas fora da lixeira, agrupadas por time e projeto. */
    public List<ArvoreSquad> arvore() {
        Map<String, List<ResumoDocumento>> porSquad = new TreeMap<>(Comparator.nullsFirst(Comparator.naturalOrder()));
        for (ResumoDocumento r : ativas()) porSquad.computeIfAbsent(r.squad(), k -> new ArrayList<>()).add(r);
        return porSquad.entrySet().stream().map(e -> {
            Map<String, List<ResumoDocumento>> porProjeto = new TreeMap<>();
            List<ResumoDocumento> soltas = new ArrayList<>();
            for (ResumoDocumento r : e.getValue()) {
                if (r.projeto() == null) soltas.add(r);
                else porProjeto.computeIfAbsent(r.projeto(), k -> new ArrayList<>()).add(r);
            }
            List<ArvoreProjeto> projetos = porProjeto.entrySet().stream()
                    .map(p -> new ArvoreProjeto(p.getKey(), p.getValue())).toList();
            return new ArvoreSquad(e.getKey(), soltas, projetos);
        }).toList();
    }

    public List<VersaoDocumento> versoes(long id) {
        obter(id);
        return repo.versoes(id);
    }

    public VersaoDocumento versao(long id, int versao) {
        obter(id);
        return repo.versao(id, versao).orElseThrow(() -> naoEncontrada("Versao " + versao + " da nota " + id));
    }

    /** Volta o conteudo e as tags de uma versao antiga, como uma edicao nova (nada e sobrescrito). */
    public Documento restaurarVersao(long id, int versao, Integer versaoAtual) {
        VersaoDocumento antiga = versao(id, versao);
        return atualizar(id, new EdicaoNota(null, antiga.conteudoMd(), antiga.tags(), versaoAtual));
    }

    private void recusarSegredos(String conteudo) {
        var achados = detector.detectar(Objects.requireNonNullElse(conteudo, ""));
        if (!achados.isEmpty())
            throw new DadosInvalidosException("O conteudo parece ter um segredo (" + DetectorDeSegredos.descrever(achados)
                    + "). Remova antes de salvar: notas nunca guardam tokens, chaves ou senhas.");
    }

    private static String vazioParaNulo(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private static RecursoNaoEncontradoException naoEncontrada(String o) {
        return new RecursoNaoEncontradoException(o + " nao encontrada");
    }
}
