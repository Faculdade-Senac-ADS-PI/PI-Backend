package br.com.chamaserv.usuarios.dto;

/** Corpo de POST /auth/register/. Os nomes viram snake_case no JSON (first_name, tipo_usuario...). */
public record RegistroRequest(
        String email,
        String username,
        String password,
        String password2,
        String firstName,
        String lastName,
        String tipoUsuario,
        String telefone,
        String endereco) {
}
