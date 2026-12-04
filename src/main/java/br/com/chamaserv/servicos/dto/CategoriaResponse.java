package br.com.chamaserv.servicos.dto;

/** Categoria como o site lê: com a quantidade de serviços ativos e de profissionais. */
public record CategoriaResponse(
        Long id,
        String slug,
        String nome,
        String descricao,
        String icone,
        long quantidadeServicos,
        long quantidadeProfissionais) {
}
