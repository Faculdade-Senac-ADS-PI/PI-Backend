package br.com.chamaserv.usuarios.dto;

import java.util.UUID;

import br.com.chamaserv.usuarios.Usuario;

/** Resposta do cadastro. Nunca inclui a senha. */
public record RegistroResponse(
        UUID id,
        String email,
        String username,
        String firstName,
        String lastName,
        String tipoUsuario,
        String telefone,
        String endereco) {

    public static RegistroResponse de(Usuario u) {
        return new RegistroResponse(u.getId(), u.getEmail(), u.getUsername(), u.getFirstName(),
                u.getLastName(), u.getTipoUsuario().valor(), u.getTelefone(), u.getEndereco());
    }
}
