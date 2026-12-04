package br.com.chamaserv.contratacoes.infraestrutura;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import br.com.chamaserv.contratacoes.aplicacao.AvaliacaoRepositorio;
import br.com.chamaserv.contratacoes.dominio.Avaliacao;

/** Adaptador: guarda e busca avaliações no banco com JPA. */
@Component
class AvaliacaoRepositorioJpa implements AvaliacaoRepositorio {

    private final AvaliacaoJpaRepository jpa;

    AvaliacaoRepositorioJpa(AvaliacaoJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void salvar(Avaliacao avaliacao) {
        jpa.saveAndFlush(AvaliacaoEntity.de(avaliacao));
    }

    @Override
    public boolean existePara(UUID contratacaoId) {
        return jpa.existsByContratacaoId(contratacaoId);
    }

    @Override
    public Map<UUID, Avaliacao> buscarDasContratacoes(Collection<UUID> contratacaoIds) {
        return jpa.findByContratacaoIdIn(contratacaoIds).stream()
                .collect(Collectors.toMap(AvaliacaoEntity::contratacaoId, AvaliacaoEntity::paraDominio));
    }
}
