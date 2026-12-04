package br.com.chamaserv.core;

import java.util.Map;

/**
 * Erro de negócio que vira uma resposta JSON padronizada:
 * {"erro": true, "status_code": N, "mensagem": "...", "detalhes": {...}}
 *
 * Equivale às exceções do DRF (ValidationError, PermissionDenied, NotFound...)
 * tratadas por apps/core/exceptions.py no Django.
 */
public class ErroApi extends RuntimeException {

    private final int status;
    private final transient Object detalhes;

    public ErroApi(int status, String mensagem, Object detalhes) {
        // sem stack trace: são erros esperados, não falhas do programa
        super(mensagem, null, false, false);
        this.status = status;
        this.detalhes = detalhes;
    }

    public int getStatus() {
        return status;
    }

    public Object getDetalhes() {
        return detalhes;
    }

    /** Erro de validação de campos: 400 com "detalhes" por campo. */
    public static ErroApi validacao(Map<String, Object> detalhes) {
        return new ErroApi(400, "Erro de validacao", detalhes);
    }

    /** 400 com uma mensagem simples (sem detalhes por campo). */
    public static ErroApi requisicaoInvalida(String mensagem) {
        return new ErroApi(400, mensagem, null);
    }

    public static ErroApi naoAutenticado(String mensagem) {
        return new ErroApi(401, mensagem, null);
    }

    public static ErroApi proibido(String mensagem) {
        return new ErroApi(403, mensagem, null);
    }

    /** 404 como o Django devolve para objeto inexistente: sem campo "mensagem". */
    public static ErroApi naoEncontrado() {
        return new ErroApi(404, null, null);
    }

    /**
     * Token inválido ao renovar ou verificar: 401 com {"detail": "...", "code": "token_not_valid"} em
     * "detalhes", como o simplejwt. O frontend só olha o status 401, mas o formato fica igual ao do Django.
     */
    public static ErroApi tokenInvalido(String detalhe) {
        Map<String, Object> detalhes = new java.util.LinkedHashMap<>();
        detalhes.put("detail", detalhe);
        detalhes.put("code", "token_not_valid");
        return new ErroApi(401, "Erro de validacao", detalhes);
    }

    public static ErroApi paginaInvalida() {
        return new ErroApi(404, "Página inválida.", null);
    }
}
