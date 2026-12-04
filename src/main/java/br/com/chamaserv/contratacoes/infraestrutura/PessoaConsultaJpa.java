package br.com.chamaserv.contratacoes.infraestrutura;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import br.com.chamaserv.contratacoes.aplicacao.PessoaConsulta;
import br.com.chamaserv.contratacoes.aplicacao.PessoaInfo;
import br.com.chamaserv.usuarios.Usuario;
import br.com.chamaserv.usuarios.UsuarioRepository;
import br.com.chamaserv.usuarios.UsuarioService;

/** Adaptador: lê os usuários (módulo "usuarios") e entrega só o que as contratações precisam. */
@Component
class PessoaConsultaJpa implements PessoaConsulta {

    private final UsuarioRepository usuarios;
    private final UsuarioService usuarioService;

    PessoaConsultaJpa(UsuarioRepository usuarios, UsuarioService usuarioService) {
        this.usuarios = usuarios;
        this.usuarioService = usuarioService;
    }

    @Override
    public Map<UUID, PessoaInfo> buscar(Collection<UUID> ids) {
        return usuarios.findAllById(ids).stream()
                .map(this::paraInfo)
                .collect(Collectors.toMap(PessoaInfo::id, info -> info));
    }

    private PessoaInfo paraInfo(Usuario u) {
        String nome = u.nomeCompleto();
        if (nome.isEmpty()) {
            nome = u.getFirstName().isEmpty() ? "Usuario" : u.getFirstName();
        }
        return new PessoaInfo(u.getId(), nome, usuarioService.urlDaFoto(u), u.getTelefone(), u.getEmail(),
                u.isAceitandoPedidos());
    }
}
