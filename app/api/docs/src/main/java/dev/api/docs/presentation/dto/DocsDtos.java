package dev.api.docs.presentation.dto;

import dev.api.docs.core.application.DocumentoService.ArvoreSquad;
import dev.api.docs.core.domain.Anexo;
import dev.api.docs.core.domain.Contato;
import dev.api.docs.core.domain.Documento;
import dev.api.docs.core.domain.ResumoDocumento;
import dev.api.docs.core.domain.TipoDocumento;
import dev.api.docs.core.domain.VersaoDocumento;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

/** Corpos de requisicao e resposta das rotas /api/docs, /api/anexos e /api/contatos. Datas no fuso da api. */
public final class DocsDtos {
    private DocsDtos() { }

    public record NotaRequest(@NotBlank String caminho, @NotNull String conteudoMd, List<String> tags) { }

    /** {@code versao} e a versao que voce leu (protege contra sobrescrever edicao de outra pessoa). */
    public record EdicaoRequest(String caminho, @NotNull String conteudoMd, List<String> tags, @NotNull Integer versao) { }

    public record RestaurarVersaoRequest(@NotNull Integer versao) { }

    public record NotaResponse(long id, String caminho, TipoDocumento tipo, String squad, String projeto, String titulo,
                               LocalDate data, List<String> tags, String conteudoMd, int versao, ZonedDateTime criadoEm,
                               ZonedDateTime atualizadoEm, ZonedDateTime excluidoEm) {
        public static NotaResponse de(Documento d, ZoneId fuso) {
            return new NotaResponse(d.id(), d.caminho().valor(), d.caminho().tipo(), d.caminho().squad(),
                    d.caminho().projeto(), d.titulo(), d.caminho().data(), d.tags(), d.conteudoMd(), d.versao(),
                    zona(d.criadoEm(), fuso), zona(d.atualizadoEm(), fuso), zona(d.excluidoEm(), fuso));
        }
    }

    /** Nota sem o conteudo. {@code trecho} so vem na busca de texto, com os termos em **negrito**. */
    public record ResumoResponse(long id, String caminho, TipoDocumento tipo, String squad, String projeto, String titulo,
                                 LocalDate data, List<String> tags, String trecho, ZonedDateTime atualizadoEm,
                                 ZonedDateTime excluidoEm) {
        public static ResumoResponse de(ResumoDocumento r, ZoneId fuso) {
            return new ResumoResponse(r.id(), r.caminho(), r.tipo(), r.squad(), r.projeto(), r.titulo(), r.data(),
                    r.tags(), r.trecho(), zona(r.atualizadoEm(), fuso), zona(r.excluidoEm(), fuso));
        }
    }

    public record ArvoreSquadResponse(String squad, List<ResumoResponse> notas, List<ArvoreProjetoResponse> projetos) {
        public static ArvoreSquadResponse de(ArvoreSquad s, ZoneId fuso) {
            return new ArvoreSquadResponse(s.squad(), resumos(s.notas(), fuso), s.projetos().stream()
                    .map(p -> new ArvoreProjetoResponse(p.projeto(), resumos(p.notas(), fuso))).toList());
        }
    }

    public record ArvoreProjetoResponse(String projeto, List<ResumoResponse> notas) { }

    /** Versao do historico; {@code conteudoMd} so vem ao pedir uma versao especifica. */
    public record VersaoResponse(int versao, String caminho, String titulo, List<String> tags, String conteudoMd,
                                 ZonedDateTime gravadaEm) {
        public static VersaoResponse resumo(VersaoDocumento v, ZoneId fuso) {
            return new VersaoResponse(v.versao(), v.caminho(), v.titulo(), v.tags(), null, zona(v.gravadaEm(), fuso));
        }

        public static VersaoResponse completa(VersaoDocumento v, ZoneId fuso) {
            return new VersaoResponse(v.versao(), v.caminho(), v.titulo(), v.tags(), v.conteudoMd(), zona(v.gravadaEm(), fuso));
        }
    }

    public record AnexoResponse(long id, long documentoId, String nome, String tipoConteudo, int tamanho, String sha256,
                                ZonedDateTime criadoEm) {
        public static AnexoResponse de(Anexo a, ZoneId fuso) {
            return new AnexoResponse(a.id(), a.documentoId(), a.nome(), a.tipoConteudo(), a.tamanho(), a.sha256(),
                    zona(a.criadoEm(), fuso));
        }
    }

    public record ContatoRequest(@NotBlank String grupo, @NotBlank String nome, @NotBlank String email, String obs) { }

    public record ContatoResponse(long id, String grupo, String nome, String email, String obs) {
        public static ContatoResponse de(Contato c) {
            return new ContatoResponse(c.id(), c.grupo(), c.nome(), c.email(), c.obs());
        }
    }

    public static List<ResumoResponse> resumos(List<ResumoDocumento> lista, ZoneId fuso) {
        return lista.stream().map(r -> ResumoResponse.de(r, fuso)).toList();
    }

    private static ZonedDateTime zona(Instant i, ZoneId fuso) {
        return i == null ? null : i.atZone(fuso);
    }
}
