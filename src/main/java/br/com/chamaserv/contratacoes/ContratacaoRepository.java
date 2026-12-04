package br.com.chamaserv.contratacoes;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface ContratacaoRepository extends JpaRepository<Contratacao, UUID>, JpaSpecificationExecutor<Contratacao> {

    /** Listagem já com serviço, categoria, cliente e profissional carregados (sem consulta extra por pedido). */
    @Override
    @EntityGraph(attributePaths = {"servico", "servico.categoria", "cliente", "profissional"})
    Page<Contratacao> findAll(Specification<Contratacao> filtro, Pageable paginacao);

    @Query("""
            select c from Contratacao c
            join fetch c.servico s join fetch s.categoria
            join fetch c.cliente join fetch c.profissional
            where c.id = :id
            """)
    Optional<Contratacao> buscarCompleta(@Param("id") UUID id);

    /**
     * Busca o pedido travando a linha até o fim da transação. Duas pessoas agindo ao mesmo
     * tempo no mesmo pedido (ex.: aceitar e cancelar) passam uma de cada vez.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Contratacao c where c.id = :id")
    Optional<Contratacao> buscarComTrava(@Param("id") UUID id);

    /** O cliente já tem pedido em andamento (pendente ou aceito) para este serviço? */
    boolean existsByServicoIdAndClienteIdAndStatusIn(UUID servicoId, UUID clienteId, Collection<StatusContratacao> status);
}
