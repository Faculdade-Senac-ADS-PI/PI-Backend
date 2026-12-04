package br.com.chamaserv.contratacoes;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AvaliacaoRepository extends JpaRepository<Avaliacao, Long> {

    @Query("select a from Avaliacao a where a.contratacao.id in :ids")
    List<Avaliacao> buscarDasContratacoes(@Param("ids") Collection<UUID> ids);

    @Query("select count(a) > 0 from Avaliacao a where a.contratacao.id = :id")
    boolean existeParaContratacao(@Param("id") UUID id);
}
