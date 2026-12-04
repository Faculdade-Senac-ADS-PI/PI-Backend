package br.com.chamaserv.contratacoes.aplicacao;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Porta: leitura de dados de pessoas (que pertencem a outro módulo). */
public interface PessoaConsulta {

    Map<UUID, PessoaInfo> buscar(Collection<UUID> ids);
}
