package br.com.chamaserv.servicos.dto;

/** Números reais da plataforma, exibidos na página inicial (nada inventado). */
public record EstatisticasResponse(
        long profissionais,
        long servicos,
        long contratacoesConcluidas,
        long avaliacoes,
        Double notaMedia) {
}
