package br.com.chamaserv.contratacoes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.chamaserv.contratacoes.dto.ContratacaoResponse;
import br.com.chamaserv.contratacoes.dto.ContratacaoResponse.AvaliacaoResumo;
import br.com.chamaserv.contratacoes.dto.ContratacaoResponse.Pessoa;
import br.com.chamaserv.contratacoes.dto.ContratacaoResponse.ServicoResumo;
import br.com.chamaserv.core.Campos;
import br.com.chamaserv.core.ErroApi;
import br.com.chamaserv.core.Fmt;
import br.com.chamaserv.core.Pagina;
import br.com.chamaserv.core.Paginador;
import br.com.chamaserv.core.Validador;
import br.com.chamaserv.servicos.Servico;
import br.com.chamaserv.servicos.ServicoRepository;
import br.com.chamaserv.usuarios.Usuario;
import br.com.chamaserv.usuarios.UsuarioRepository;
import br.com.chamaserv.usuarios.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;

/** Pedidos de contratação entre clientes e profissionais, e a avaliação depois de concluídos. */
@Service
public class ContratacaoService {

    private static final int TAMANHO_MINIMO_MENSAGEM = 10;
    private static final int TAMANHO_MAXIMO_TEXTO = 1000;

    private final ContratacaoRepository contratacoes;
    private final AvaliacaoRepository avaliacoes;
    private final ServicoRepository servicos;
    private final UsuarioRepository usuarios;
    private final UsuarioService usuarioService;

    public ContratacaoService(ContratacaoRepository contratacoes, AvaliacaoRepository avaliacoes,
            ServicoRepository servicos, UsuarioRepository usuarios, UsuarioService usuarioService) {
        this.contratacoes = contratacoes;
        this.avaliacoes = avaliacoes;
        this.servicos = servicos;
        this.usuarios = usuarios;
        this.usuarioService = usuarioService;
    }

    // ------------------------------------------------------------------ leitura

    /** Meus pedidos (como cliente ou como profissional). Filtros: ?papel=cliente|profissional e ?status=. */
    @Transactional(readOnly = true)
    public Pagina<ContratacaoResponse> listar(Usuario atual, HttpServletRequest req) {
        UUID eu = atual.getId();
        Specification<Contratacao> filtro = (r, q, cb) -> cb.or(
                cb.equal(r.get("cliente").get("id"), eu), cb.equal(r.get("profissional").get("id"), eu));

        String papel = req.getParameter("papel");
        if ("cliente".equals(papel)) {
            filtro = filtro.and((r, q, cb) -> cb.equal(r.get("cliente").get("id"), eu));
        } else if ("profissional".equals(papel)) {
            filtro = filtro.and((r, q, cb) -> cb.equal(r.get("profissional").get("id"), eu));
        }
        // Um status que não existe é ignorado (não dá erro), como no Django.
        StatusContratacao status = StatusContratacao.de(req.getParameter("status"));
        if (status != null) {
            filtro = filtro.and((r, q, cb) -> cb.equal(r.get("status"), status));
        }

        Specification<Contratacao> consulta = filtro;
        Pagina<Contratacao> pagina = Paginador.paginar(req,
                Sort.by(Sort.Order.desc("criadoEm"), Sort.Order.asc("id")),
                p -> contratacoes.findAll(consulta, p), Function.identity());
        return new Pagina<>(pagina.count(), pagina.totalPages(), pagina.currentPage(), pagina.next(),
                pagina.previous(), montar(pagina.results(), atual));
    }

    /** Detalhe. Quem não participa do pedido recebe 404 (não dá para descobrir que ele existe). */
    @Transactional(readOnly = true)
    public ContratacaoResponse detalhar(Usuario atual, UUID id) {
        Contratacao c = contratacoes.buscarCompleta(id).orElseThrow(ErroApi::naoEncontrado);
        exigirParticipante(c, atual);
        return montar(List.of(c), atual).getFirst();
    }

    // ---------------------------------------------------------------- criação

    /** O cliente pede um serviço. Campos: servico (id) e mensagem (mínimo de 10 caracteres). */
    @Transactional
    public ContratacaoResponse criar(Usuario atual, Map<String, Object> corpo) {
        Validador v = new Validador();

        Servico servico = lerServico(v, corpo);
        String mensagem = null;
        if (!corpo.containsKey("mensagem")) {
            v.erro("mensagem", Campos.OBRIGATORIO);
        } else {
            mensagem = Campos.texto(v, "mensagem", corpo.get("mensagem"), TAMANHO_MAXIMO_TEXTO, false);
            if (mensagem != null && mensagem.length() < TAMANHO_MINIMO_MENSAGEM) {
                v.erro("mensagem", "Descreva o que voce precisa (minimo de 10 caracteres).");
            }
        }

        // Regras do pedido: só conferidas quando os campos individuais estão corretos.
        if (!v.temErros()) {
            Usuario profissional = servico.getUsuario();
            if (!servico.isAtivo()) {
                v.erro("servico", "Este servico nao esta disponivel.");
            } else if (profissional.getId().equals(atual.getId())) {
                v.erro("servico", "Voce nao pode contratar o seu proprio servico.");
            } else if (!profissional.isAceitandoPedidos()) {
                v.erro("servico", "Este profissional nao esta aceitando novos pedidos no momento.");
            } else if (contratacoes.existsByServicoIdAndClienteIdAndStatusIn(servico.getId(), atual.getId(),
                    Set.of(StatusContratacao.PENDENTE, StatusContratacao.ACEITA))) {
                v.erro("servico", "Voce ja tem um pedido em aberto para este servico.");
            }
        }
        v.lancarSeHouverErros();

        Contratacao c = new Contratacao();
        c.setServico(servico);
        c.setCliente(usuarios.getReferenceById(atual.getId()));
        c.setProfissional(servico.getUsuario());
        c.setMensagem(mensagem);
        contratacoes.saveAndFlush(c);
        return montar(List.of(c), atual).getFirst();
    }

    private Servico lerServico(Validador v, Map<String, Object> corpo) {
        if (!corpo.containsKey("servico")) {
            v.erro("servico", Campos.OBRIGATORIO);
            return null;
        }
        Object bruto = corpo.get("servico");
        if (bruto == null) {
            v.erro("servico", Campos.NULO);
            return null;
        }
        UUID id;
        try {
            id = UUID.fromString(bruto.toString().strip());
        } catch (IllegalArgumentException e) {
            id = null;
        }
        Servico servico = id == null ? null : servicos.buscarCompleto(id).orElse(null);
        if (servico == null) {
            v.erro("servico", "Pk inválido \"" + bruto + "\" - objeto não existe.");
        }
        return servico;
    }

    // ------------------------------------------------------------------- ações

    /**
     * Aceitar, recusar, concluir ou cancelar. Ordem das conferências: o pedido existe e a pessoa
     * participa (404), a pessoa tem o papel certo (403), o status permite a ação (400).
     */
    @Transactional
    public ContratacaoResponse executar(Usuario atual, UUID id, Acao acao) {
        Contratacao c = contratacoes.buscarComTrava(id).orElseThrow(ErroApi::naoEncontrado);
        exigirParticipante(c, atual);

        if (c.papelDe(atual) != acao.quem()) {
            throw ErroApi.proibido("Somente o " + acao.quem().valor() + " pode " + acao.nome() + " esta contratacao.");
        }
        if (!acao.origens().contains(c.getStatus())) {
            throw ErroApi.validacao(new Validador().erroTexto("status", "Nao e possivel " + acao.nome()
                    + " uma contratacao " + c.getStatus().rotulo().toLowerCase() + ".").erros());
        }

        c.setStatus(acao.destino());
        if (acao.destino() == StatusContratacao.CONCLUIDA) {
            c.setConcluidaEm(Instant.now());
        }
        contratacoes.saveAndFlush(c);
        return montar(List.of(c), atual).getFirst();
    }

    /** O cliente avalia (nota de 1 a 5) um pedido concluído. Só uma vez por pedido. */
    @Transactional
    public ContratacaoResponse avaliar(Usuario atual, UUID id, Map<String, Object> corpo) {
        Contratacao c = contratacoes.buscarComTrava(id).orElseThrow(ErroApi::naoEncontrado);
        exigirParticipante(c, atual);

        if (c.papelDe(atual) != Acao.Papel.CLIENTE) {
            throw ErroApi.proibido("Somente o cliente pode avaliar esta contratacao.");
        }
        if (c.getStatus() != StatusContratacao.CONCLUIDA) {
            throw ErroApi.validacao(new Validador()
                    .erroTexto("status", "So e possivel avaliar depois que o servico for concluido.").erros());
        }
        if (avaliacoes.existeParaContratacao(id)) {
            throw ErroApi.validacao(new Validador()
                    .erroTexto("avaliacao", "Esta contratacao ja foi avaliada.").erros());
        }

        Validador v = new Validador();
        Integer nota = null;
        if (!corpo.containsKey("nota")) {
            v.erro("nota", Campos.OBRIGATORIO);
        } else if (corpo.get("nota") == null) {
            v.erro("nota", Campos.NULO);
        } else {
            nota = Campos.inteiro(v, "nota", corpo.get("nota"), 1, 5);
        }
        String comentario = "";
        if (corpo.containsKey("comentario")) {
            comentario = Campos.texto(v, "comentario", corpo.get("comentario"), TAMANHO_MAXIMO_TEXTO, true);
        }
        v.lancarSeHouverErros();

        Avaliacao a = new Avaliacao();
        a.setContratacao(c);
        a.setNota(nota.shortValue());
        a.setComentario(comentario);
        avaliacoes.saveAndFlush(a);
        return montar(List.of(c), atual).getFirst();
    }

    // --------------------------------------------------------------- respostas

    private static void exigirParticipante(Contratacao c, Usuario atual) {
        if (c.papelDe(atual) == null) {
            throw ErroApi.naoEncontrado();
        }
    }

    /** Monta as respostas de uma lista de pedidos, buscando as avaliações de todos de uma vez. */
    private List<ContratacaoResponse> montar(List<Contratacao> lista, Usuario atual) {
        if (lista.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = lista.stream().map(Contratacao::getId).toList();
        Map<UUID, Avaliacao> avaliadas = avaliacoes.buscarDasContratacoes(ids).stream()
                .collect(Collectors.toMap(a -> a.getContratacao().getId(), Function.identity()));

        List<ContratacaoResponse> respostas = new ArrayList<>();
        for (Contratacao c : lista) {
            Avaliacao avaliacao = avaliadas.get(c.getId());
            Acao.Papel papel = c.papelDe(atual);
            // Telefone e e-mail só aparecem depois que o profissional aceita (LGPD).
            boolean contato = c.getStatus() == StatusContratacao.ACEITA
                    || c.getStatus() == StatusContratacao.CONCLUIDA;
            Servico s = c.getServico();

            respostas.add(new ContratacaoResponse(
                    c.getId(), c.getStatus().valor(), c.getStatus().rotulo(), c.getMensagem(),
                    Fmt.dataHora(c.getCriadoEm()), Fmt.dataHora(c.getAtualizadoEm()), Fmt.dataHora(c.getConcluidaEm()),
                    new ServicoResumo(s.getId(), s.getTitulo(), s.getCategoria().getNome(),
                            s.getPreco() == null ? null : s.getPreco().doubleValue(), Fmt.preco(s.getPreco())),
                    pessoa(c.getCliente(), contato),
                    pessoa(c.getProfissional(), contato),
                    avaliacao == null ? null : new AvaliacaoResumo(avaliacao.getNota(), avaliacao.getComentario(),
                            Fmt.dataHoraUtc(avaliacao.getCriadoEm())),
                    papel == null ? null : papel.valor(),
                    acoesDisponiveis(c, papel, avaliacao != null)));
        }
        return respostas;
    }

    /** O que a pessoa pode fazer agora, na ordem aceitar, recusar, concluir, cancelar (e avaliar por último). */
    private static List<String> acoesDisponiveis(Contratacao c, Acao.Papel papel, boolean jaAvaliada) {
        List<String> acoes = new ArrayList<>();
        for (Acao acao : Acao.values()) {
            if (acao.quem() == papel && acao.origens().contains(c.getStatus())) {
                acoes.add(acao.nome());
            }
        }
        if (papel == Acao.Papel.CLIENTE && c.getStatus() == StatusContratacao.CONCLUIDA && !jaAvaliada) {
            acoes.add("avaliar");
        }
        return acoes;
    }

    private Pessoa pessoa(Usuario u, boolean comContato) {
        String nome = u.nomeCompleto();
        if (nome.isEmpty()) {
            nome = u.getFirstName().isEmpty() ? "Usuario" : u.getFirstName();
        }
        return new Pessoa(u.getId(), nome, usuarioService.urlDaFoto(u),
                comContato ? u.getTelefone() : null, comContato ? u.getEmail() : null);
    }
}
