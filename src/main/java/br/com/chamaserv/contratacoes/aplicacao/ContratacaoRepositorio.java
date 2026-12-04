package br.com.chamaserv.contratacoes.aplicacao;

import java.util.Optional;
import java.util.UUID;

import br.com.chamaserv.contratacoes.dominio.Contratacao;
import br.com.chamaserv.contratacoes.dominio.Papel;
import br.com.chamaserv.contratacoes.dominio.StatusContratacao;

/** Porta: como os casos de uso guardam e buscam pedidos. Quem implementa (JPA, por exemplo) fica fora. */
public interface ContratacaoRepositorio {

    void salvar(Contratacao contratacao);

    Optional<Contratacao> buscarPorId(UUID id);

    /** Busca travando o pedido até o fim da transação: duas ações simultâneas passam uma de cada vez. */
    Optional<Contratacao> buscarComTrava(UUID id);

    /** O cliente já tem pedido em andamento (pendente ou aceito) para este serviço? */
    boolean existeEmAberto(UUID servicoId, UUID clienteId);

    /** Pedidos em que a pessoa participa, do mais novo para o mais antigo. papel e status são filtros opcionais (null = todos). */
    ResultadoPaginado<Contratacao> listarDoUsuario(UUID usuarioId, Papel papel, StatusContratacao status,
            int pagina, int tamanho);
}
