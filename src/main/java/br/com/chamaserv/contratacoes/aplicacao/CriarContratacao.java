package br.com.chamaserv.contratacoes.aplicacao;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import br.com.chamaserv.contratacoes.dominio.Contratacao;
import br.com.chamaserv.contratacoes.dominio.ContratacaoExcecao;
import br.com.chamaserv.contratacoes.dominio.ContratacaoExcecao.ErroDeCampo;

/** Caso de uso: o cliente pede um serviço a um profissional. */
public class CriarContratacao {

    /** "servico" e "mensagem" chegam como o cliente mandou (null = não enviado). */
    public record Comando(String servico, UUID clienteId, String mensagem) {
    }

    private final ContratacaoRepositorio contratacoes;
    private final ServicoConsulta servicos;
    private final PessoaConsulta pessoas;
    private final MontadorDeDetalhes montador;
    private final Transacao transacao;
    private final Clock relogio;

    public CriarContratacao(ContratacaoRepositorio contratacoes, ServicoConsulta servicos, PessoaConsulta pessoas,
            MontadorDeDetalhes montador, Transacao transacao, Clock relogio) {
        this.contratacoes = contratacoes;
        this.servicos = servicos;
        this.pessoas = pessoas;
        this.montador = montador;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    public ContratacaoDetalhada executar(Comando comando) {
        return transacao.escrita(() -> {
            // 1) Campos: o serviço existe? a mensagem está correta? (os dois erros saem juntos)
            List<ErroDeCampo> erros = new ArrayList<>();
            ServicoInfo servico = null;
            if (comando.servico() == null) {
                erros.add(ErroDeCampo.lista("servico", "Este campo é obrigatório."));
            } else {
                servico = buscarServico(comando.servico());
                if (servico == null) {
                    erros.add(ErroDeCampo.lista("servico",
                            "Pk inválido \"" + comando.servico() + "\" - objeto não existe."));
                }
            }
            String erroMensagem = Contratacao.validarMensagem(comando.mensagem());
            if (erroMensagem != null) {
                erros.add(ErroDeCampo.lista("mensagem", erroMensagem));
            }
            if (!erros.isEmpty()) {
                throw ContratacaoExcecao.invalida(erros);
            }

            // 2) Regras do pedido
            UUID profissionalId = servico.profissionalId();
            if (!servico.ativo()) {
                throw ContratacaoExcecao.invalida("servico", "Este servico nao esta disponivel.");
            }
            if (profissionalId.equals(comando.clienteId())) {
                throw ContratacaoExcecao.invalida("servico", "Voce nao pode contratar o seu proprio servico.");
            }
            boolean aceitando = pessoas.buscar(List.of(profissionalId)).get(profissionalId).aceitandoPedidos();
            if (!aceitando) {
                throw ContratacaoExcecao.invalida("servico",
                        "Este profissional nao esta aceitando novos pedidos no momento.");
            }
            if (contratacoes.existeEmAberto(servico.id(), comando.clienteId())) {
                throw ContratacaoExcecao.invalida("servico", "Voce ja tem um pedido em aberto para este servico.");
            }

            Contratacao nova = Contratacao.nova(servico.id(), comando.clienteId(), profissionalId,
                    comando.mensagem(), relogio.instant());
            contratacoes.salvar(nova);
            return montador.montar(List.of(nova), comando.clienteId()).getFirst();
        });
    }

    /** Aceita só ids bem formados; qualquer outra coisa é tratada como serviço inexistente. */
    private ServicoInfo buscarServico(String texto) {
        try {
            return servicos.buscar(UUID.fromString(texto.strip())).orElse(null);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
