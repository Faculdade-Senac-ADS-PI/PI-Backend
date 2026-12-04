package br.com.chamaserv.usuarios.dto;

/** Corpo de POST /auth/login/. Aceita "email" ou "username" (compatibilidade). */
public record LoginRequest(String email, String username, String password) {
}
