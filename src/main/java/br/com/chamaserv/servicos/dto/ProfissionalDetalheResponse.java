package br.com.chamaserv.servicos.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import br.com.chamaserv.servicos.dto.ProfissionalResponse.CategoriaResumo;

/** Perfil público completo: os campos do card mais os serviços, as avaliações e a distribuição das notas. */
public record ProfissionalDetalheResponse(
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
        String membroDesde,
        List<ServicoResumo> servicos,
        List<AvaliacaoPublica> avaliacoes,
        Map<String, Long> distribuicaoNotas) {

    public static ProfissionalDetalheResponse de(ProfissionalResponse card, List<ServicoResumo> servicos,
            List<AvaliacaoPublica> avaliacoes, Map<String, Long> distribuicao) {
        return new ProfissionalDetalheResponse(card.id(), card.nome(), card.fotoPerfil(), card.tipoUsuario(),
                card.profissao(), card.bio(), card.cidade(), card.anosExperiencia(), card.aceitandoPedidos(),
                card.categorias(), card.precoMinimo(), card.notaMedia(), card.totalAvaliacoes(),
                card.totalConcluidos(), card.totalServicos(), card.membroDesde(), servicos, avaliacoes, distribuicao);
    }

    public record ServicoResumo(
            UUID id,
            String titulo,
            String descricao,
            Categoria categoria,
            String preco,
            String precoFormatado,
            String tipoPreco,
            String localizacao) {

        public record Categoria(String slug, String nome) {
        }
    }

    /** Avaliação exibida no perfil. Do cliente aparece só o primeiro nome. */
    public record AvaliacaoPublica(
            long id,
            int nota,
            String comentario,
            String criadoEm,
            Cliente cliente,
            String servico) {

        public record Cliente(String nome, String fotoPerfil) {
        }
    }
}
