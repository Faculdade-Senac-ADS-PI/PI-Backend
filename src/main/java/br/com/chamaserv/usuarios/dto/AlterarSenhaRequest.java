package br.com.chamaserv.usuarios.dto;

/** Corpo de POST /auth/change-password/. */
public record AlterarSenhaRequest(String passwordAtual, String novaPassword, String novaPassword2) {
}
