package br.com.chamaserv.contratacoes.infraestrutura;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.chamaserv.contratacoes.dominio.StatusContratacao;
import jakarta.persistence.LockModeType;

interface ContratacaoJpaRepository
        extends JpaRepository<ContratacaoEntity, UUID>, JpaSpecificationExecutor<ContratacaoEntity> {

    /** Trava a linha até o fim da transação (duas ações no mesmo pedido passam uma de cada vez). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ContratacaoEntity c where c.id = :id")
    Optional<ContratacaoEntity> buscarComTrava(@Param("id") UUID id);

    boolean existsByServicoIdAndClienteIdAndStatusIn(UUID servicoId, UUID clienteId,
            Collection<StatusContratacao> status);
}
