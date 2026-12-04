package br.com.chamaserv.contratacoes.dominio;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Pedido de contratação de um serviço feito por um cliente. É o coração das regras de negócio:
 * quem pode fazer o quê, e em que situação do pedido.
 *
 * Esta classe é Java puro: não conhece banco, HTTP nem framework. O pagamento é combinado fora da
 * plataforma, então nenhum dado financeiro é guardado.
 */
public final class Contratacao {

    public static final int MENSAGEM_MINIMA = 10;
    public static final int MENSAGEM_MAXIMA = 1000;

    private final UUID id;
    private final UUID servicoId;
    private final UUID clienteId;
    private final UUID profissionalId;
    private final String mensagem;
    private StatusContratacao status;
    private final Instant criadoEm;
    private Instant atualizadoEm;
    private Instant concluidaEm;

    private Contratacao(UUID id, UUID servicoId, UUID clienteId, UUID profissionalId, String mensagem,
            StatusContratacao status, Instant criadoEm, Instant atualizadoEm, Instant concluidaEm) {
        this.id = id;
        this.servicoId = servicoId;
        this.clienteId = clienteId;
        this.profissionalId = profissionalId;
        this.mensagem = mensagem;
        this.status = status;
        this.criadoEm = criadoEm;
        this.atualizadoEm = atualizadoEm;
        this.concluidaEm = concluidaEm;
    }

    /** Cria um pedido novo (sempre começa pendente). A mensagem precisa ser válida. */
    public static Contratacao nova(UUID servicoId, UUID clienteId, UUID profissionalId, String mensagem,
            Instant agora) {
        String erro = validarMensagem(mensagem);
        if (erro != null) {
            throw ContratacaoExcecao.invalida("mensagem", erro);
        }
        return new Contratacao(UUID.randomUUID(), servicoId, clienteId, profissionalId, mensagem.strip(),
                StatusContratacao.PENDENTE, agora, agora, null);
    }

    /** Recria um pedido já gravado (usado pela camada de persistência). */
    public static Contratacao reconstituir(UUID id, UUID servicoId, UUID clienteId, UUID profissionalId,
            String mensagem, StatusContratacao status, Instant criadoEm, Instant atualizadoEm, Instant concluidaEm) {
        return new Contratacao(id, servicoId, clienteId, profissionalId, mensagem, status, criadoEm, atualizadoEm,
                concluidaEm);
    }

    /** Confere a descrição do pedido. Devolve a mensagem de erro, ou null se estiver correta. */
    public static String validarMensagem(String bruta) {
        if (bruta == null) {
            return "Este campo é obrigatório.";
        }
        String texto = bruta.strip();
        if (texto.isEmpty()) {
            return "Este campo não pode ser em branco.";
        }
        if (texto.length() > MENSAGEM_MAXIMA) {
            return "Certifique-se de que este campo não tenha mais de " + MENSAGEM_MAXIMA + " caracteres.";
        }
        if (texto.length() < MENSAGEM_MINIMA) {
            return "Descreva o que voce precisa (minimo de " + MENSAGEM_MINIMA + " caracteres).";
        }
        return null;
    }

    /** O lado do pedido em que a pessoa está, ou null se ela não participa. */
    public Papel papelDe(UUID usuarioId) {
        if (usuarioId.equals(clienteId)) {
            return Papel.CLIENTE;
        }
        if (usuarioId.equals(profissionalId)) {
            return Papel.PROFISSIONAL;
        }
        return null;
    }

    /** Telefone e e-mail das partes só aparecem depois que o profissional aceita (LGPD). */
    public boolean contatoLiberado() {
        return status == StatusContratacao.ACEITA || status == StatusContratacao.CONCLUIDA;
    }

    /**
     * Aceitar, recusar, concluir ou cancelar. Ordem das conferências: a pessoa participa (404),
     * tem o papel certo (403) e o status atual permite a ação (400).
     */
    public void executar(Acao acao, UUID usuarioId, Instant agora) {
        Papel papel = papelDe(usuarioId);
        if (papel == null) {
            throw ContratacaoExcecao.naoEncontrada();
        }
        if (papel != acao.quem()) {
            throw ContratacaoExcecao.semPermissao(
                    "Somente o " + acao.quem().valor() + " pode " + acao.nome() + " esta contratacao.");
        }
        if (!acao.origens().contains(status)) {
            throw ContratacaoExcecao.invalidaTexto("status", "Nao e possivel " + acao.nome()
                    + " uma contratacao " + status.rotulo().toLowerCase() + ".");
        }
        status = acao.destino();
        atualizadoEm = agora;
        if (status == StatusContratacao.CONCLUIDA) {
            concluidaEm = agora;
        }
    }

    /**
     * O cliente avalia o pedido concluído. Conferências, em ordem: participa (404), é o cliente (403),
     * está concluído (400), ainda não foi avaliado (400) e, por fim, os valores da avaliação (400).
     */
    public Avaliacao avaliar(UUID usuarioId, String notaCrua, String comentarioCru, boolean jaAvaliada,
            Instant agora) {
        Papel papel = papelDe(usuarioId);
        if (papel == null) {
            throw ContratacaoExcecao.naoEncontrada();
        }
        if (papel != Papel.CLIENTE) {
            throw ContratacaoExcecao.semPermissao("Somente o cliente pode avaliar esta contratacao.");
        }
        if (status != StatusContratacao.CONCLUIDA) {
            throw ContratacaoExcecao.invalidaTexto("status", "So e possivel avaliar depois que o servico for concluido.");
        }
        if (jaAvaliada) {
            throw ContratacaoExcecao.invalidaTexto("avaliacao", "Esta contratacao ja foi avaliada.");
        }
        return Avaliacao.criar(id, notaCrua, comentarioCru, agora);
    }

    /** O que a pessoa pode fazer agora, na ordem aceitar, recusar, concluir, cancelar (e avaliar por último). */
    public List<String> acoesDisponiveis(Papel papel, boolean jaAvaliada) {
        List<String> acoes = new ArrayList<>();
        for (Acao acao : Acao.values()) {
            if (acao.quem() == papel && acao.origens().contains(status)) {
                acoes.add(acao.nome());
            }
        }
        if (papel == Papel.CLIENTE && status == StatusContratacao.CONCLUIDA && !jaAvaliada) {
            acoes.add("avaliar");
        }
        return acoes;
    }

    public UUID id() {
        return id;
    }

    public UUID servicoId() {
        return servicoId;
    }

    public UUID clienteId() {
        return clienteId;
    }

    public UUID profissionalId() {
        return profissionalId;
    }

    public String mensagem() {
        return mensagem;
    }

    public StatusContratacao status() {
        return status;
    }

    public Instant criadoEm() {
        return criadoEm;
    }

    public Instant atualizadoEm() {
        return atualizadoEm;
    }

    public Instant concluidaEm() {
        return concluidaEm;
    }
}
