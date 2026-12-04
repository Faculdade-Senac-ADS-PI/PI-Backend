package br.com.chamaserv.contratacoes.aplicacao;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import br.com.chamaserv.contratacoes.dominio.Avaliacao;
import br.com.chamaserv.contratacoes.dominio.Contratacao;
import br.com.chamaserv.contratacoes.dominio.ContratacaoExcecao;

/** Caso de uso: o cliente avalia um pedido concluído. */
public class AvaliarContratacao {

    /** "nota" e "comentario" chegam em texto, como o cliente mandou (null = não enviado). */
    public record Comando(UUID contratacaoId, UUID usuarioId, String nota, String comentario) {
    }

    private final ContratacaoRepositorio contratacoes;
    private final AvaliacaoRepositorio avaliacoes;
    private final MontadorDeDetalhes montador;
    private final Transacao transacao;
    private final Clock relogio;

    public AvaliarContratacao(ContratacaoRepositorio contratacoes, AvaliacaoRepositorio avaliacoes,
            MontadorDeDetalhes montador, Transacao transacao, Clock relogio) {
        this.contratacoes = contratacoes;
        this.avaliacoes = avaliacoes;
        this.montador = montador;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    public ContratacaoDetalhada executar(Comando comando) {
        return transacao.escrita(() -> {
            Contratacao contratacao = contratacoes.buscarComTrava(comando.contratacaoId())
                    .orElseThrow(ContratacaoExcecao::naoEncontrada);
            Avaliacao avaliacao = contratacao.avaliar(comando.usuarioId(), comando.nota(), comando.comentario(),
                    avaliacoes.existePara(contratacao.id()), relogio.instant());
            avaliacoes.salvar(avaliacao);
            return montador.montar(List.of(contratacao), comando.usuarioId()).getFirst();
        });
    }
}
