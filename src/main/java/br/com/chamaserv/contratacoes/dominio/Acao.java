package br.com.chamaserv.contratacoes.dominio;

import static br.com.chamaserv.contratacoes.dominio.StatusContratacao.ACEITA;
import static br.com.chamaserv.contratacoes.dominio.StatusContratacao.CANCELADA;
import static br.com.chamaserv.contratacoes.dominio.StatusContratacao.CONCLUIDA;
import static br.com.chamaserv.contratacoes.dominio.StatusContratacao.PENDENTE;
import static br.com.chamaserv.contratacoes.dominio.StatusContratacao.RECUSADA;

import java.util.Set;

/**
 * Ações que mudam o status de um pedido: de quais status partem, para qual vão e quem pode fazer.
 * A ordem aqui é a ordem em que aparecem em "acoes" na resposta.
 */
public enum Acao {
    ACEITAR("aceitar", Set.of(PENDENTE), ACEITA, Papel.PROFISSIONAL),
    RECUSAR("recusar", Set.of(PENDENTE), RECUSADA, Papel.PROFISSIONAL),
    CONCLUIR("concluir", Set.of(ACEITA), CONCLUIDA, Papel.PROFISSIONAL),
    CANCELAR("cancelar", Set.of(PENDENTE, ACEITA), CANCELADA, Papel.CLIENTE);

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
