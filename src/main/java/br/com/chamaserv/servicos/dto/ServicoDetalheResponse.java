package br.com.chamaserv.servicos.dto;

import java.util.UUID;

/** Serviço completo (GET /servicos/{id}/ e resposta de criar/editar). "categoria" é o ID da categoria. */
public record ServicoDetalheResponse(
        UUID id,
        String titulo,
        String descricao,
        Long categoria,
        String categoriaNome,
        String preco,
        String precoFormatado,
        String tipoPreco,
        String localizacao,
        boolean ativo,
        String criadoEm,
        String atualizadoEm,
        Autor autor) {

    public record Autor(
            UUID id,
            String nome,
            String tipoUsuario,
            String profissao,
            String bio,
            String telefone,
            String fotoPerfil,
            long quantidadeServicos) {
    }
}
