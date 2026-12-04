package br.com.chamaserv.contratacoes.aplicacao;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import br.com.chamaserv.contratacoes.dominio.Acao;
import br.com.chamaserv.contratacoes.dominio.Contratacao;
import br.com.chamaserv.contratacoes.dominio.ContratacaoExcecao;

/** Caso de uso: aceitar, recusar, concluir ou cancelar um pedido. As regras ficam no domínio. */
public class ExecutarAcao {

    public record Comando(UUID contratacaoId, UUID usuarioId, Acao acao) {
    }

    private final ContratacaoRepositorio contratacoes;
    private final MontadorDeDetalhes montador;
    private final Transacao transacao;
    private final Clock relogio;

    public ExecutarAcao(ContratacaoRepositorio contratacoes, MontadorDeDetalhes montador, Transacao transacao,
            Clock relogio) {
        this.contratacoes = contratacoes;
        this.montador = montador;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    public ContratacaoDetalhada executar(Comando comando) {
        return transacao.escrita(() -> {
            Contratacao contratacao = contratacoes.buscarComTrava(comando.contratacaoId())
                    .orElseThrow(ContratacaoExcecao::naoEncontrada);
            contratacao.executar(comando.acao(), comando.usuarioId(), relogio.instant());
            contratacoes.salvar(contratacao);
            return montador.montar(List.of(contratacao), comando.usuarioId()).getFirst();
        });
    }
}
