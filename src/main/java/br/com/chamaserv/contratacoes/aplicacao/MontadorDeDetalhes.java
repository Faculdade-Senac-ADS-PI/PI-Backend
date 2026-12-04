package br.com.chamaserv.contratacoes.aplicacao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import br.com.chamaserv.contratacoes.dominio.Avaliacao;
import br.com.chamaserv.contratacoes.dominio.Contratacao;
import br.com.chamaserv.contratacoes.dominio.Papel;

/** Monta a visão completa de uma lista de pedidos buscando serviços, pessoas e avaliações de uma vez só. */
public class MontadorDeDetalhes {

    private final AvaliacaoRepositorio avaliacoes;
    private final ServicoConsulta servicos;
    private final PessoaConsulta pessoas;

    public MontadorDeDetalhes(AvaliacaoRepositorio avaliacoes, ServicoConsulta servicos, PessoaConsulta pessoas) {
        this.avaliacoes = avaliacoes;
        this.servicos = servicos;
        this.pessoas = pessoas;
    }

    /** "usuarioId" é quem está olhando: define o papel e as ações disponíveis. */
    public List<ContratacaoDetalhada> montar(List<Contratacao> lista, UUID usuarioId) {
        if (lista.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = lista.stream().map(Contratacao::id).toList();
        Map<UUID, Avaliacao> avaliadas = avaliacoes.buscarDasContratacoes(ids);
        Map<UUID, ServicoInfo> dosServicos = servicos.buscarVarios(
                lista.stream().map(Contratacao::servicoId).collect(Collectors.toSet()));
        Set<UUID> pessoasIds = lista.stream()
                .flatMap(c -> Stream.of(c.clienteId(), c.profissionalId()))
                .collect(Collectors.toSet());
        Map<UUID, PessoaInfo> dasPessoas = pessoas.buscar(pessoasIds);

        List<ContratacaoDetalhada> resultado = new ArrayList<>();
        for (Contratacao c : lista) {
            Avaliacao avaliacao = avaliadas.get(c.id());
            Papel papel = c.papelDe(usuarioId);
            resultado.add(new ContratacaoDetalhada(
                    c,
                    dosServicos.get(c.servicoId()),
                    dasPessoas.get(c.clienteId()),
                    dasPessoas.get(c.profissionalId()),
                    avaliacao,
                    papel,
                    c.acoesDisponiveis(papel, avaliacao != null),
                    c.contatoLiberado()));
        }
        return resultado;
    }
}
