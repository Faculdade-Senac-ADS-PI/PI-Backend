package br.com.chamaserv.contratacoes.aplicacao;

import java.util.List;

import br.com.chamaserv.contratacoes.dominio.Avaliacao;
import br.com.chamaserv.contratacoes.dominio.Contratacao;
import br.com.chamaserv.contratacoes.dominio.Papel;

/**
 * Uma contratação pronta para ser exibida, do ponto de vista de quem está olhando: junta o pedido
 * com os dados do serviço e das pessoas, a avaliação (se houver), o papel e as ações disponíveis.
 */
public record ContratacaoDetalhada(
        Contratacao contratacao,
        ServicoInfo servico,
        PessoaInfo cliente,
        PessoaInfo profissional,
        Avaliacao avaliacao,
        Papel papel,
        List<String> acoes,
        boolean contatoLiberado) {
}
