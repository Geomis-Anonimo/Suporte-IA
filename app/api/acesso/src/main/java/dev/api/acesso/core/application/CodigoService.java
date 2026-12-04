package dev.api.acesso.core.application;

import dev.api.acesso.core.application.port.CodigoRepository;
import dev.api.acesso.core.application.port.EmailPort;
import dev.api.acesso.core.domain.Finalidade;
import dev.api.acesso.core.domain.Registros.CodigoVerificacao;
import dev.api.acesso.core.domain.Segredos;
import dev.api.acesso.core.domain.Usuario;
import dev.api.shared.core.port.RelogioPort;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Codigos de 6 digitos por e-mail. Cada codigo vale 10 minutos, uma vez so, ate 5 tentativas, e esta ligado a
 * um desafio aleatorio devolvido no passo anterior. Reenvio: 1 por minuto e 5 por hora. No banco, so hashes.
 */
public class CodigoService {
    public static final Duration VALIDADE = Duration.ofMinutes(10);

    /** Resultado da conferencia. {@code usuarioId} vem mesmo com codigo errado (para a escada da conta). */
    public record Conferencia(Long usuarioId, boolean correto) { }

    private final CodigoRepository codigos;
    private final EmailPort email;
    private final RelogioPort relogio;

    public CodigoService(CodigoRepository codigos, EmailPort email, RelogioPort relogio) {
        this.codigos = codigos;
        this.email = email;
        this.relogio = relogio;
    }

    /** Gera, guarda (so hashes) e envia o codigo. Devolve o desafio, que precisa voltar junto com o codigo. */
    public String enviar(Usuario usuario, Finalidade finalidade) {
        Instant agora = relogio.agora();
        if (codigos.contarCriadosDesde(usuario.id(), agora.minus(Duration.ofMinutes(1))) >= 1
                || codigos.contarCriadosDesde(usuario.id(), agora.minus(Duration.ofHours(1))) >= 5)
            throw new LimiteDeCodigoException();
        codigos.invalidarAbertos(usuario.id(), finalidade, agora);
        String desafio = Segredos.novoToken();
        String codigo = Segredos.novoCodigo();
        codigos.salvar(new CodigoVerificacao(null, usuario.id(), finalidade, Segredos.hash(desafio),
                Segredos.hashDoCodigo(desafio, codigo), agora.plus(VALIDADE), 0, null, agora));
        email.enviar(usuario.email(), assunto(finalidade), texto(finalidade, codigo));
        return desafio;
    }

    /** Dono do desafio, sem gastar o codigo (para checar a escada antes de conferir). */
    public Optional<Long> dono(String desafio) {
        if (desafio == null || desafio.isBlank()) return Optional.empty();
        return codigos.buscarPorDesafio(Segredos.hash(desafio)).map(CodigoVerificacao::usuarioId);
    }

    public Conferencia conferir(String desafio, String codigo, Finalidade finalidade) {
        if (desafio == null || desafio.isBlank() || codigo == null) return new Conferencia(null, false);
        Optional<CodigoVerificacao> achado = codigos.buscarPorDesafio(Segredos.hash(desafio));
        if (achado.isEmpty()) return new Conferencia(null, false);
        CodigoVerificacao c = achado.get();
        Instant agora = relogio.agora();
        if (c.finalidade() != finalidade || !c.utilizavel(agora)) return new Conferencia(c.usuarioId(), false);
        boolean confere = Segredos.iguais(Segredos.hashDoCodigo(desafio, codigo.strip()), c.codigoHash());
        if (!confere) {
            codigos.somarTentativa(c.id());
            return new Conferencia(c.usuarioId(), false);
        }
        return new Conferencia(c.usuarioId(), codigos.marcarUsado(c.id(), agora));
    }

    private static String assunto(Finalidade f) {
        return f == Finalidade.LOGIN ? "Seu codigo de acesso ao Geomis" : "Codigo para definir sua senha no Geomis";
    }

    private static String texto(Finalidade f, String codigo) {
        String para = f == Finalidade.LOGIN ? "entrar no Geomis" : "definir sua senha no Geomis";
        return "Seu codigo para " + para + " e: " + codigo + "\n\n"
                + "Ele vale por 10 minutos e so pode ser usado uma vez.\n"
                + "Se nao foi voce, ignore este e-mail: sem o codigo, ninguem entra.\n";
    }
}
