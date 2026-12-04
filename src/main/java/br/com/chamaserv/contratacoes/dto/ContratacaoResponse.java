package br.com.chamaserv.contratacoes.dto;

import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Contratação como o site lê, do ponto de vista de quem está olhando.
 * "papel" diz de que lado a pessoa está e "acoes" lista o que ela pode fazer agora.
 */
public record ContratacaoResponse(
        UUID id,
        String status,
        String statusDisplay,
        String mensagem,
        String criadoEm,
        String atualizadoEm,
        String concluidaEm,
        ServicoResumo servico,
        Pessoa cliente,
        Pessoa profissional,
        AvaliacaoResumo avaliacao,
        String papel,
        List<String> acoes) {

    /** "preco" aqui é número (não texto), como o Django devolve neste campo. */
    public record ServicoResumo(UUID id, String titulo, String categoria, Double preco, String precoFormatado) {
    }

    /**
     * Dados mínimos de quem participa (LGPD). telefone e email só existem depois que o
     * profissional aceita o pedido; antes disso as chaves nem aparecem na resposta.
     */
    public record Pessoa(
            UUID id,
            String nome,
            String fotoPerfil,
            @JsonInclude(JsonInclude.Include.NON_NULL) String telefone,
            @JsonInclude(JsonInclude.Include.NON_NULL) String email) {
    }

    public record AvaliacaoResumo(int nota, String comentario, String criadoEm) {
    }
}
