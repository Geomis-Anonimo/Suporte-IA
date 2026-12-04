package dev.api.agente.infra.persistence;

import dev.api.agente.core.application.port.ConversaRepository;
import dev.api.agente.core.application.port.ModeloIA.Mensagem;
import dev.api.agente.core.domain.Conversa;
import dev.api.agente.core.domain.MensagemGravada;
import dev.api.shared.core.RecursoNaoEncontradoException;
import dev.api.shared.core.port.UsuarioAtualPort;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;

/** Adaptador JPA da porta {@link ConversaRepository}, sempre restrito ao usuario da sessao. */
public class JpaConversaRepository implements ConversaRepository {
    private final ConversaJpaRepository conversas;
    private final MensagemJpaRepository mensagens;
    private final UsuarioAtualPort usuario;

    public JpaConversaRepository(ConversaJpaRepository conversas, MensagemJpaRepository mensagens, UsuarioAtualPort usuario) {
        this.conversas = conversas;
        this.mensagens = mensagens;
        this.usuario = usuario;
    }

    @Override
    public Conversa criar(String canal, Instant quando) {
        return conversas.save(ConversaEntity.nova(usuario.id(), canal, quando)).paraDominio();
    }

    @Override
    public Optional<Conversa> buscar(long id) {
        return conversas.findByIdAndUsuarioId(id, usuario.id()).map(ConversaEntity::paraDominio);
    }

    @Override
    public List<Conversa> listar(int limite) {
        return conversas.findByUsuarioIdOrderByAtualizadaEmDesc(usuario.id(), Limit.of(limite)).stream()
                .map(ConversaEntity::paraDominio).toList();
    }

    @Override
    public void definirTitulo(long id, String titulo) {
        conversas.definirTitulo(id, usuario.id(), titulo);
    }

    @Override
    public MensagemGravada adicionar(long conversaId, Mensagem mensagem, Instant quando) {
        exigirDono(conversaId);
        MensagemGravada gravada = mensagens.save(MensagemEntity.de(conversaId, mensagem, quando)).paraDominio();
        conversas.tocar(conversaId, usuario.id(), quando);
        return gravada;
    }

    @Override
    public List<MensagemGravada> mensagens(long conversaId, Long antesDeId, int limite) {
        exigirDono(conversaId);
        List<MensagemEntity> desc = antesDeId == null
                ? mensagens.findByConversaIdOrderByIdDesc(conversaId, Limit.of(limite))
                : mensagens.findByConversaIdAndIdLessThanOrderByIdDesc(conversaId, antesDeId, Limit.of(limite));
        List<MensagemGravada> lista = new ArrayList<>(desc.stream().map(MensagemEntity::paraDominio).toList());
        Collections.reverse(lista);
        return lista;
    }

    private void exigirDono(long conversaId) {
        if (!conversas.existsByIdAndUsuarioId(conversaId, usuario.id()))
            throw new RecursoNaoEncontradoException("Conversa " + conversaId + " nao encontrada");
    }
}
