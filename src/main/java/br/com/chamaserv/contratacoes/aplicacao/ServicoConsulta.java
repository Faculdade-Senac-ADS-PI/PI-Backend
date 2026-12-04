package br.com.chamaserv.contratacoes.aplicacao;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Porta: leitura de serviços (que pertencem a outro módulo). */
public interface ServicoConsulta {

    Optional<ServicoInfo> buscar(UUID id);

    Map<UUID, ServicoInfo> buscarVarios(Collection<UUID> ids);
}
