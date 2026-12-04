package br.com.chamaserv.core;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Padroniza o formato de erro de toda a API (equivale a apps/core/exceptions.py):
 * {"erro": true, "status_code": 400, "mensagem": "...", "detalhes": {...}}
 */
@RestControllerAdvice
public class ErroHandler {

    private static final Logger log = LoggerFactory.getLogger(ErroHandler.class);

    /** Monta o corpo padrão. "mensagem" e "detalhes" só aparecem quando existem. */
    public static Map<String, Object> corpo(int status, String mensagem, Object detalhes) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("erro", true);
        corpo.put("status_code", status);
        if (mensagem != null) {
            corpo.put("mensagem", mensagem);
        }
        if (detalhes != null) {
            corpo.put("detalhes", detalhes);
        }
        return corpo;
    }

    private static ResponseEntity<Map<String, Object>> resposta(int status, String mensagem, Object detalhes) {
        return ResponseEntity.status(status).body(corpo(status, mensagem, detalhes));
    }

    @ExceptionHandler(ErroApi.class)
    public ResponseEntity<Map<String, Object>> erroApi(ErroApi e) {
        return resposta(e.getStatus(), e.getMessage(), e.getDetalhes());
    }

    /** Rota inexistente ou id malformado na URL (ex.: UUID inválido): 404, como no Django. */
    @ExceptionHandler({NoResourceFoundException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, Object>> naoEncontrado(Exception e) {
        return resposta(404, null, null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> metodoNaoPermitido(HttpRequestMethodNotSupportedException e) {
        return resposta(405, "Método \"" + e.getMethod() + "\" não é permitido.", null);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> tipoNaoSuportado(HttpMediaTypeNotSupportedException e) {
        String tipo = e.getContentType() == null ? "" : e.getContentType().toString();
        return resposta(415, "Tipo de mídia \"" + tipo + "\" não é suportado na requisição.", null);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> corpoIlegivel(HttpMessageNotReadableException e) {
        return resposta(400, "JSON parse error - o corpo da requisição não é um JSON válido.", null);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Map<String, Object>> parametroAusente(MissingServletRequestParameterException e) {
        return resposta(400, "Erro de validacao",
                Map.of(e.getParameterName(), List.of("Este campo é obrigatório.")));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> arquivoGrande(MaxUploadSizeExceededException e) {
        return resposta(400, "Erro de validacao",
                Map.of("foto_perfil", List.of("A imagem é muito grande. O tamanho máximo é 5 MB.")));
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<Map<String, Object>> multipartInvalido(MultipartException e) {
        return resposta(400, "Erro de validacao",
                Map.of("foto_perfil", List.of("Não foi possível ler o arquivo enviado.")));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> inesperado(Exception e) {
        log.error("Erro inesperado", e);
        return resposta(500, "Erro interno do servidor.", null);
    }
}
