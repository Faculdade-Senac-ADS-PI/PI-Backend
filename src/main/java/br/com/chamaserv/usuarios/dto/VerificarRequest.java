package br.com.chamaserv.usuarios.dto;

/** Corpo de POST /auth/token/verify/. */
public record VerificarRequest(String token) {
}
