package br.com.chamaserv.servicos;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ServicoRepository extends JpaRepository<Servico, UUID>, JpaSpecificationExecutor<Servico> {

    /** Listagem com o autor e a categoria já carregados (evita uma consulta extra por serviço). */
    @Override
    @EntityGraph(attributePaths = {"usuario", "categoria"})
    Page<Servico> findAll(Specification<Servico> filtro, Pageable paginacao);

    @Query("select s from Servico s join fetch s.usuario join fetch s.categoria where s.id = :id")
    Optional<Servico> buscarCompleto(@Param("id") UUID id);

    /** O serviço já foi contratado? Se sim, não pode ser apagado (só desativado). */
    @Query(value = "select exists (select 1 from contratacoes where servico_id = :id)", nativeQuery = true)
    boolean temContratacoes(@Param("id") UUID id);
}
