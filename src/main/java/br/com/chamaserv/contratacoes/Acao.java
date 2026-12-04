package br.com.chamaserv.contratacoes;

import java.util.Set;

import static br.com.chamaserv.contratacoes.StatusContratacao.ACEITA;
import static br.com.chamaserv.contratacoes.StatusContratacao.CANCELADA;
import static br.com.chamaserv.contratacoes.StatusContratacao.CONCLUIDA;
import static br.com.chamaserv.contratacoes.StatusContratacao.PENDENTE;
import static br.com.chamaserv.contratacoes.StatusContratacao.RECUSADA;

/**
 * Ações que mudam o status de um pedido: de quais status partem, para qual vão e quem pode fazer.
 * A ordem aqui é a ordem em que aparecem em "acoes" na resposta.
 */
public enum Acao {
    ACEITAR("aceitar", Set.of(PENDENTE), ACEITA, Papel.PROFISSIONAL),
    RECUSAR("recusar", Set.of(PENDENTE), RECUSADA, Papel.PROFISSIONAL),
    CONCLUIR("concluir", Set.of(ACEITA), CONCLUIDA, Papel.PROFISSIONAL),
    CANCELAR("cancelar", Set.of(PENDENTE, ACEITA), CANCELADA, Papel.CLIENTE);

    /** O lado do pedido em que a pessoa está. */
    public enum Papel {
        CLIENTE("cliente"),
        PROFISSIONAL("profissional");

        private final String valor;

        Papel(String valor) {
            this.valor = valor;
        }

        public String valor() {
            return valor;
        }
    }

    private final String nome;
    private final Set<StatusContratacao> origens;
    private final StatusContratacao destino;
    private final Papel quem;

    Acao(String nome, Set<StatusContratacao> origens, StatusContratacao destino, Papel quem) {
        this.nome = nome;
        this.origens = origens;
        this.destino = destino;
        this.quem = quem;
    }

    public String nome() {
        return nome;
    }

    public Set<StatusContratacao> origens() {
        return origens;
    }

    public StatusContratacao destino() {
        return destino;
    }

    public Papel quem() {
        return quem;
    }
}
