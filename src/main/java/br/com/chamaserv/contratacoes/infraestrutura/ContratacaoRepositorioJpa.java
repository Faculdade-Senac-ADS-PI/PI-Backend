package br.com.chamaserv.contratacoes.infraestrutura;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import br.com.chamaserv.contratacoes.aplicacao.ContratacaoRepositorio;
import br.com.chamaserv.contratacoes.aplicacao.ResultadoPaginado;
import br.com.chamaserv.contratacoes.dominio.Contratacao;
import br.com.chamaserv.contratacoes.dominio.Papel;
import br.com.chamaserv.contratacoes.dominio.StatusContratacao;

/** Adaptador: guarda e busca pedidos no banco com JPA, implementando a porta da camada de aplicação. */
@Component
class ContratacaoRepositorioJpa implements ContratacaoRepositorio {

    private final ContratacaoJpaRepository jpa;

    ContratacaoRepositorioJpa(ContratacaoJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void salvar(Contratacao contratacao) {
        jpa.saveAndFlush(ContratacaoEntity.de(contratacao));
    }

    @Override
    public Optional<Contratacao> buscarPorId(UUID id) {
        return jpa.findById(id).map(ContratacaoEntity::paraDominio);
    }

    @Override
    public Optional<Contratacao> buscarComTrava(UUID id) {
        return jpa.buscarComTrava(id).map(ContratacaoEntity::paraDominio);
    }

    @Override
    public boolean existeEmAberto(UUID servicoId, UUID clienteId) {
        return jpa.existsByServicoIdAndClienteIdAndStatusIn(servicoId, clienteId,
                Set.of(StatusContratacao.PENDENTE, StatusContratacao.ACEITA));
    }

    @Override
    public ResultadoPaginado<Contratacao> listarDoUsuario(UUID usuarioId, Papel papel, StatusContratacao status,
            int pagina, int tamanho) {
        Specification<ContratacaoEntity> filtro = (r, q, cb) -> {
            var comoCliente = cb.equal(r.get("clienteId"), usuarioId);
            var comoProfissional = cb.equal(r.get("profissionalId"), usuarioId);
            var participa = papel == Papel.CLIENTE ? comoCliente
                    : papel == Papel.PROFISSIONAL ? comoProfissional
                    : cb.or(comoCliente, comoProfissional);
            return status == null ? participa : cb.and(participa, cb.equal(r.get("status"), status));
        };
        // id no fim só garante uma ordem estável entre páginas
        Page<ContratacaoEntity> encontrados = jpa.findAll(filtro, PageRequest.of(pagina, tamanho,
                Sort.by(Sort.Order.desc("criadoEm"), Sort.Order.asc("id"))));
        return new ResultadoPaginado<>(
                encontrados.getContent().stream().map(ContratacaoEntity::paraDominio).toList(),
                encontrados.getTotalElements());
    }
}
