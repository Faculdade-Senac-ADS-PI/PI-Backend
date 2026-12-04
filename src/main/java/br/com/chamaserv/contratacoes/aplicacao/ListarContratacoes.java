package br.com.chamaserv.contratacoes.aplicacao;

import java.util.UUID;

import br.com.chamaserv.contratacoes.dominio.Contratacao;
import br.com.chamaserv.contratacoes.dominio.Papel;
import br.com.chamaserv.contratacoes.dominio.StatusContratacao;

/** Caso de uso: listar os pedidos em que a pessoa participa (como cliente ou como profissional). */
public class ListarContratacoes {

    private final ContratacaoRepositorio contratacoes;
    private final MontadorDeDetalhes montador;
    private final Transacao transacao;

    public ListarContratacoes(ContratacaoRepositorio contratacoes, MontadorDeDetalhes montador,
            Transacao transacao) {
        this.contratacoes = contratacoes;
        this.montador = montador;
        this.transacao = transacao;
    }

    /** "papel" e "status" são filtros em texto; valores desconhecidos são ignorados (não dão erro). */
    public ResultadoPaginado<ContratacaoDetalhada> executar(UUID usuarioId, String papel, String status,
            int pagina, int tamanho) {
        return transacao.leitura(() -> {
            ResultadoPaginado<Contratacao> encontrados = contratacoes.listarDoUsuario(
                    usuarioId, Papel.de(papel), StatusContratacao.de(status), pagina, tamanho);
            return new ResultadoPaginado<>(montador.montar(encontrados.itens(), usuarioId), encontrados.total());
        });
    }
}
