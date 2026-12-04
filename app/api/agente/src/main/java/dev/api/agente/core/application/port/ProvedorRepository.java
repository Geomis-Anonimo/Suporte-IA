package dev.api.agente.core.application.port;

import dev.api.agente.core.domain.ProvedorIA;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Provedores do usuario da sessao (o adaptador filtra tudo pelo dono). */
public interface ProvedorRepository {

    /** Insere (id nulo) ou atualiza os dados (a chave so muda por {@link #gravarChave}). */
    ProvedorIA salvar(ProvedorIA provedor);

    Optional<ProvedorIA> buscarPorId(long id);

    List<ProvedorIA> listar();

    boolean existeNome(String nome, Long ignorarId);

    boolean remover(long id);

    /** {@code cifrada} nula apaga a chave. */
    void gravarChave(long id, byte[] cifrada, String chaveFinal);

    Optional<byte[]> chaveCifrada(long id);

    /** Todas as chaves cifradas do usuario (o proxy de saida procura cada uma no texto enviado). */
    List<byte[]> todasAsChavesCifradas();

    void registrarTeste(long id, boolean ok, Instant quando);

    Optional<Long> ativo();

    void definirAtivo(Long provedorId, Instant quando);
}
