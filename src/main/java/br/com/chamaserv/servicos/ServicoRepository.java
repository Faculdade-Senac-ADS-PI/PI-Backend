package br.com.chamaserv.servicos;

import java.util.Collection;
import java.util.List;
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

    /** Serviços ativos dos usuários informados, do mais antigo para o mais novo, já com a categoria. */
    @Query("""
            select s from Servico s join fetch s.categoria
            where s.usuario.id in :ids and s.ativo = true
            order by s.criadoEm asc, s.id asc
            """)
    List<Servico> buscarAtivosDosUsuarios(@Param("ids") Collection<UUID> ids);

    /** Serviços pelos ids, já com a categoria carregada. */
    @Query("select s from Servico s join fetch s.categoria where s.id in :ids")
    List<Servico> buscarComCategoria(@Param("ids") Collection<UUID> ids);

    @Query("select s from Servico s join fetch s.usuario join fetch s.categoria where s.id = :id")
    Optional<Servico> buscarCompleto(@Param("id") UUID id);

    /** O serviço já foi contratado? Se sim, não pode ser apagado (só desativado). */
    @Query(value = "select exists (select 1 from contratacoes where servico_id = :id)", nativeQuery = true)
    boolean temContratacoes(@Param("id") UUID id);
}
