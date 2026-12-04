package br.com.chamaserv.usuarios.dto;

/** Resposta do login: {"refresh": "...", "access": "..."}. Na renovação o formato é o mesmo. */
public record TokensResponse(String refresh, String access) {
}
