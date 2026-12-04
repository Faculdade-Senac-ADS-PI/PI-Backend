package br.com.chamaserv.servicos.dto;

import java.util.UUID;

/**
 * Serviço na listagem (GET /servicos/). "categoria" é o NOME da categoria e "preco" vem como
 * texto com 2 casas (ex.: "80.00"), como o Django REST Framework devolve decimais.
 */
public record ServicoListResponse(
        UUID id,
        String titulo,
        String descricao,
        String categoria,
        String preco,
        String precoFormatado,
        String tipoPreco,
        String localizacao,
        boolean ativo,
        String criadoEm,
        Autor autor) {

    public record Autor(UUID id, String nome, String tipoUsuario, String fotoPerfil) {
    }
}
