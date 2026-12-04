package br.com.chamaserv.core;

import java.util.List;

/**
 * Envelope de paginação da API (igual ao PadraoPaginacao do Django).
 * O Jackson converte os nomes para snake_case: total_pages, current_page.
 */
public record Pagina<T>(
        long count,
        int totalPages,
        int currentPage,
        String next,
        String previous,
        List<T> results) {
}
