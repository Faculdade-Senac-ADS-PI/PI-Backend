package br.com.chamaserv.servicos.dto;

import java.util.List;
import java.util.UUID;

/**
 * Card do profissional na busca. Não traz telefone nem e-mail (contato só é liberado
 * depois que o pedido é aceito). "precoMinimo" vem como texto com 2 casas; "notaMedia"
 * é número com 1 casa, ou null quando ainda não há avaliações.
 */
public record ProfissionalResponse(
        UUID id,
        String nome,
        String fotoPerfil,
        String tipoUsuario,
        String profissao,
        String bio,
        String cidade,
        Short anosExperiencia,
        boolean aceitandoPedidos,
        List<CategoriaResumo> categorias,
        String precoMinimo,
        Double notaMedia,
        long totalAvaliacoes,
        long totalConcluidos,
        int totalServicos,
        String membroDesde) {

    public record CategoriaResumo(String slug, String nome, String icone) {
    }
}
