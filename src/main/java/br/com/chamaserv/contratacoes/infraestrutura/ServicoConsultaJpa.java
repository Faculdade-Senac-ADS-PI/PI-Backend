package br.com.chamaserv.contratacoes.infraestrutura;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import br.com.chamaserv.contratacoes.aplicacao.ServicoConsulta;
import br.com.chamaserv.contratacoes.aplicacao.ServicoInfo;
import br.com.chamaserv.servicos.Servico;
import br.com.chamaserv.servicos.ServicoRepository;

/** Adaptador: lê os serviços (módulo "servicos") e entrega só o que as contratações precisam. */
@Component
class ServicoConsultaJpa implements ServicoConsulta {

    private final ServicoRepository servicos;

    ServicoConsultaJpa(ServicoRepository servicos) {
        this.servicos = servicos;
    }

    @Override
    public Optional<ServicoInfo> buscar(UUID id) {
        return servicos.buscarCompleto(id).map(ServicoConsultaJpa::paraInfo);
    }

    @Override
    public Map<UUID, ServicoInfo> buscarVarios(Collection<UUID> ids) {
        return servicos.buscarComCategoria(ids).stream()
                .map(ServicoConsultaJpa::paraInfo)
                .collect(Collectors.toMap(ServicoInfo::id, info -> info));
    }

    private static ServicoInfo paraInfo(Servico s) {
        return new ServicoInfo(s.getId(), s.getTitulo(), s.getCategoria().getNome(), s.getPreco(), s.isAtivo(),
                s.getUsuario().getId());
    }
}
