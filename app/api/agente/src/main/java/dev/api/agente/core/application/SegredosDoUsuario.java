package dev.api.agente.core.application;

import dev.api.agente.core.application.port.CifraPort;
import dev.api.agente.core.application.port.ProvedorRepository;
import dev.api.shared.core.port.UsuarioAtualPort;
import java.util.List;

/** Segredos cadastrados pelo usuario da sessao (as chaves de IA), decifrados so em memoria e so na hora do uso. */
public class SegredosDoUsuario {
    private final ProvedorRepository provedores;
    private final CifraPort cifra;
    private final UsuarioAtualPort usuario;

    public SegredosDoUsuario(ProvedorRepository provedores, CifraPort cifra, UsuarioAtualPort usuario) {
        this.provedores = provedores;
        this.cifra = cifra;
        this.usuario = usuario;
    }

    public List<String> valores() {
        String contexto = "usuario:" + usuario.id();
        return provedores.todasAsChavesCifradas().stream().map(c -> cifra.decifrar(c, contexto)).toList();
    }
}
