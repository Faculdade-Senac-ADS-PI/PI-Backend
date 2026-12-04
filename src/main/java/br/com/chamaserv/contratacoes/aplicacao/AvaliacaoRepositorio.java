package br.com.chamaserv.contratacoes.aplicacao;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

import br.com.chamaserv.contratacoes.dominio.Avaliacao;

/** Porta: como os casos de uso guardam e buscam avaliações. */
public interface AvaliacaoRepositorio {

    void salvar(Avaliacao avaliacao);

    boolean existePara(UUID contratacaoId);

    /** As avaliações dos pedidos informados, por id do pedido (pedidos sem avaliação ficam de fora). */
    Map<UUID, Avaliacao> buscarDasContratacoes(Collection<UUID> contratacaoIds);
}
