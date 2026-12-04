package br.com.chamaserv.contratacoes.aplicacao;

import java.util.List;
import java.util.UUID;

import br.com.chamaserv.contratacoes.dominio.Contratacao;
import br.com.chamaserv.contratacoes.dominio.ContratacaoExcecao;

/** Caso de uso: ver um pedido. Quem não participa recebe "não encontrada". */
public class DetalharContratacao {

    private final ContratacaoRepositorio contratacoes;
    private final MontadorDeDetalhes montador;
    private final Transacao transacao;

    public DetalharContratacao(ContratacaoRepositorio contratacoes, MontadorDeDetalhes montador,
            Transacao transacao) {
        this.contratacoes = contratacoes;
        this.montador = montador;
        this.transacao = transacao;
    }

    public ContratacaoDetalhada executar(UUID contratacaoId, UUID usuarioId) {
        return transacao.leitura(() -> {
            Contratacao contratacao = contratacoes.buscarPorId(contratacaoId)
                    .orElseThrow(ContratacaoExcecao::naoEncontrada);
            if (contratacao.papelDe(usuarioId) == null) {
                throw ContratacaoExcecao.naoEncontrada();
            }
            return montador.montar(List.of(contratacao), usuarioId).getFirst();
        });
    }
}
