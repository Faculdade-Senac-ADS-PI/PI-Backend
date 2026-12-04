package br.com.chamaserv.usuarios.dto;

import java.util.UUID;

/**
 * Perfil do usuário logado (GET/PATCH /auth/profile/). Nunca inclui senha ou tokens.
 * foto_perfil é a URL absoluta da foto, ou null.
 */
public record UsuarioResponse(
        UUID id,
        String email,
        String username,
        String firstName,
        String lastName,
        String tipoUsuario,
        String telefone,
        String bio,
        String endereco,
        String fotoPerfil,
        String profissao,
        Short anosExperiencia,
        boolean aceitandoPedidos,
        String dataNascimento,
        String dateJoined,
        long quantidadeServicos) {
}
