package br.com.chamaserv.contratacoes.infraestrutura;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface AvaliacaoJpaRepository extends JpaRepository<AvaliacaoEntity, Long> {

    List<AvaliacaoEntity> findByContratacaoIdIn(Collection<UUID> contratacaoIds);

    boolean existsByContratacaoId(UUID contratacaoId);
}
