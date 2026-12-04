package br.com.chamaserv.usuarios.dto;

/** Corpo de POST /auth/token/refresh/. */
public record RenovarRequest(String refresh) {
}
