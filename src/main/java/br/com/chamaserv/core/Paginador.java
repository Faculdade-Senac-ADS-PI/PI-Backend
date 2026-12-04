package br.com.chamaserv.core;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.util.UriComponentsBuilder;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Pagina uma consulta lendo ?page= e ?page_size= da requisição.
 * Regras do PadraoPaginacao: 20 itens por padrão, máximo 100, ?page=last aceito,
 * página fora do intervalo responde 404 "Página inválida.".
 */
public final class Paginador {

    public static final int TAMANHO_PADRAO = 20;
    public static final int TAMANHO_MAXIMO = 100;

    private Paginador() {
    }

    public static <E, R> Pagina<R> paginar(
            HttpServletRequest requisicao,
            Sort ordem,
            Function<Pageable, Page<E>> consulta,
            Function<E, R> conversor) {

        int tamanho = lerTamanho(requisicao.getParameter("page_size"));
        String pedida = requisicao.getParameter("page");

        int pagina;
        Page<E> resultado;
        if ("last".equals(pedida)) {
            Page<E> primeira = consulta.apply(PageRequest.of(0, tamanho, ordem));
            pagina = Math.max(1, primeira.getTotalPages());
            resultado = pagina == 1 ? primeira : consulta.apply(PageRequest.of(pagina - 1, tamanho, ordem));
        } else {
            pagina = lerPagina(pedida);
            resultado = consulta.apply(PageRequest.of(pagina - 1, tamanho, ordem));
        }

        int totalPaginas = Math.max(1, resultado.getTotalPages());
        if (pagina > totalPaginas) {
            throw ErroApi.paginaInvalida();
        }

        return new Pagina<>(
                resultado.getTotalElements(),
                totalPaginas,
                pagina,
                pagina < totalPaginas ? link(requisicao, pagina + 1) : null,
                pagina > 1 ? link(requisicao, pagina - 1) : null,
                resultado.getContent().stream().map(conversor).toList());
    }

    private static int lerTamanho(String valor) {
        if (valor == null) {
            return TAMANHO_PADRAO;
        }
        try {
            int n = Integer.parseInt(valor.trim());
            if (n < 1) {
                return TAMANHO_PADRAO;
            }
            return Math.min(n, TAMANHO_MAXIMO);
        } catch (NumberFormatException e) {
            return TAMANHO_PADRAO;
        }
    }

    private static int lerPagina(String valor) {
        if (valor == null) {
            return 1;
        }
        try {
            int n = Integer.parseInt(valor.trim());
            if (n < 1) {
                throw ErroApi.paginaInvalida();
            }
            return n;
        } catch (NumberFormatException e) {
            throw ErroApi.paginaInvalida();
        }
    }

    /**
     * Link absoluto para outra página, mantendo os demais parâmetros (a página 1 não leva ?page=).
     * Os parâmetros saem em ordem alfabética, como no DRF (page antes de page_size).
     */
    private static String link(HttpServletRequest requisicao, int pagina) {
        Map<String, List<String>> parametros = new TreeMap<>();
        requisicao.getParameterMap().forEach((nome, valores) -> parametros.put(nome, List.of(valores)));
        if (pagina == 1) {
            parametros.remove("page");
        } else {
            parametros.put("page", List.of(String.valueOf(pagina)));
        }
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(requisicao.getRequestURL().toString());
        parametros.forEach((nome, valores) -> valores.forEach(valor -> builder.queryParam(nome, valor)));
        return builder.build().encode().toUriString();
    }
}
