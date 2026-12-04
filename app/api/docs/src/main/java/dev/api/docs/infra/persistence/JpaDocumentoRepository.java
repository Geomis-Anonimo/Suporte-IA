package dev.api.docs.infra.persistence;

import dev.api.docs.core.application.port.DocumentoRepository;
import dev.api.docs.core.domain.Documento;
import dev.api.docs.core.domain.ResumoDocumento;
import dev.api.docs.core.domain.VersaoDocumento;
import dev.api.shared.core.ConflitoException;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.UsuarioAtualPort;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;

/** Adaptador JPA (PostgreSQL) da porta {@link DocumentoRepository}, sempre restrito ao usuario da sessao. */
public class JpaDocumentoRepository implements DocumentoRepository {
    private final DocumentoJpaRepository jpa;
    private final DocumentoVersaoJpaRepository versoes;
    private final UsuarioAtualPort usuario;

    public JpaDocumentoRepository(DocumentoJpaRepository jpa, DocumentoVersaoJpaRepository versoes, UsuarioAtualPort usuario) {
        this.jpa = jpa;
        this.versoes = versoes;
        this.usuario = usuario;
    }

    @Override
    public Documento inserir(Documento nova) {
        return jpa.save(DocumentoEntity.de(nova, usuario.id())).paraDominio();
    }

    @Override
    @Transactional
    public Documento atualizar(Documento anterior, Documento editada) {
        DocumentoEntity linha = jpa.travarPorId(anterior.id(), usuario.id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Nota " + anterior.id() + " nao encontrada"));
        if (linha.versao() != anterior.versao())
            throw new ConflitoException("A nota mudou desde que voce leu (versao atual " + linha.versao() + "); recarregue");
        // o historico guarda o que esta no banco (nao o que veio de fora)
        versoes.save(DocumentoVersaoEntity.de(anterior.id(), VersaoDocumento.de(linha.paraDominio())));
        linha.aplicar(editada);
        return linha.paraDominio();
    }

    @Override
    public void definirExclusao(long id, Instant quando) {
        jpa.definirExclusao(id, usuario.id(), quando);
    }

    @Override
    public Optional<Documento> buscarPorId(long id) {
        return jpa.findByIdAndUsuarioId(id, usuario.id()).map(DocumentoEntity::paraDominio);
    }

    @Override
    public Optional<Documento> buscarPorCaminho(String caminho) {
        return jpa.findByUsuarioIdAndCaminho(usuario.id(), caminho).map(DocumentoEntity::paraDominio);
    }

    @Override
    public boolean existeCaminho(String caminho) {
        return jpa.existsByUsuarioIdAndCaminho(usuario.id(), caminho);
    }

    @Override
    public List<ResumoDocumento> buscar(Filtro f) {
        long dono = usuario.id();
        String tipo = f.tipo() == null ? null : f.tipo().name();
        List<DocumentoJpaRepository.IdTrecho> achados = f.busca() == null
                ? jpa.listar(dono, f.squad(), f.projeto(), tipo, f.tag(), f.limite(), f.offset())
                : jpa.buscarTexto(dono, f.busca(), f.squad(), f.projeto(), tipo, f.tag(), f.limite(), f.offset());
        if (achados.isEmpty()) return List.of();
        Map<Long, ResumoDocumento> porId = jpa.findByUsuarioIdAndIdIn(dono,
                        achados.stream().map(DocumentoJpaRepository.IdTrecho::getId).toList())
                .stream().map(JpaDocumentoRepository::resumo).collect(Collectors.toMap(ResumoDocumento::id, Function.identity()));
        // mantem a ordem da consulta (relevancia ou data) e junta o trecho
        return achados.stream().map(a -> porId.get(a.getId()).comTrecho(a.getTrecho())).toList();
    }

    @Override
    public List<ResumoDocumento> listarAtivos() {
        return jpa.findByUsuarioIdAndExcluidoEmIsNullOrderByCaminho(usuario.id()).stream()
                .map(JpaDocumentoRepository::resumo).toList();
    }

    @Override
    public List<ResumoDocumento> listarLixeira() {
        return jpa.findByUsuarioIdAndExcluidoEmIsNotNullOrderByExcluidoEmDesc(usuario.id()).stream()
                .map(JpaDocumentoRepository::resumo).toList();
    }

    /** O historico so e lido depois de conferir que a nota e do usuario. */
    @Override
    public List<VersaoDocumento> versoes(long documentoId) {
        if (!jpa.existsByIdAndUsuarioId(documentoId, usuario.id())) return List.of();
        return versoes.findByDocumentoIdOrderByVersaoDesc(documentoId).stream().map(DocumentoVersaoEntity::paraDominio).toList();
    }

    @Override
    public Optional<VersaoDocumento> versao(long documentoId, int versao) {
        if (!jpa.existsByIdAndUsuarioId(documentoId, usuario.id())) return Optional.empty();
        return versoes.findByDocumentoIdAndVersao(documentoId, versao).map(DocumentoVersaoEntity::paraDominio);
    }

    private static ResumoDocumento resumo(DocumentoJpaRepository.ResumoView v) {
        return new ResumoDocumento(v.getId(), v.getCaminho(), v.getTipo(), v.getSquad(), v.getProjeto(), v.getTitulo(),
                v.getData(), v.getTags(), null, v.getAtualizadoEm(), v.getExcluidoEm());
    }
}
