package br.com.chamaserv.contratacoes.web;

import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.chamaserv.contratacoes.aplicacao.AvaliarContratacao;
import br.com.chamaserv.contratacoes.aplicacao.CriarContratacao;
import br.com.chamaserv.contratacoes.aplicacao.DetalharContratacao;
import br.com.chamaserv.contratacoes.aplicacao.ExecutarAcao;
import br.com.chamaserv.contratacoes.aplicacao.ListarContratacoes;
import br.com.chamaserv.contratacoes.aplicacao.ResultadoPaginado;
import br.com.chamaserv.contratacoes.aplicacao.ContratacaoDetalhada;
import br.com.chamaserv.contratacoes.dominio.Acao;
import br.com.chamaserv.contratacoes.dominio.ContratacaoExcecao;
import br.com.chamaserv.core.ErroHandler;
import br.com.chamaserv.core.Pagina;
import br.com.chamaserv.core.Paginador;
import br.com.chamaserv.core.Validador;
import br.com.chamaserv.usuarios.Usuario;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Pedidos de contratação (todas as rotas exigem login). Esta é a camada web: lê a requisição, chama
 * o caso de uso certo e devolve o JSON. Nenhuma regra de negócio mora aqui.
 */
@Tag(name = "contratacoes", description = "Pedidos de contratação e avaliações")
@RestController
@RequestMapping("/api/v1/contratacoes")
public class ContratacaoController {

    private final CriarContratacao criar;
    private final ListarContratacoes listar;
    private final DetalharContratacao detalhar;
    private final ExecutarAcao executarAcao;
    private final AvaliarContratacao avaliar;

    public ContratacaoController(CriarContratacao criar, ListarContratacoes listar, DetalharContratacao detalhar,
            ExecutarAcao executarAcao, AvaliarContratacao avaliar) {
        this.criar = criar;
        this.listar = listar;
        this.detalhar = detalhar;
        this.executarAcao = executarAcao;
        this.avaliar = avaliar;
    }

    @GetMapping("/")
    public Pagina<ContratacaoResponse> listar(@AuthenticationPrincipal Usuario atual, HttpServletRequest req) {
        return Paginador.paginar(req, Sort.unsorted(), pagina -> {
            ResultadoPaginado<ContratacaoDetalhada> r = listar.executar(atual.getId(), req.getParameter("papel"),
                    req.getParameter("status"), pagina.getPageNumber(), pagina.getPageSize());
            return new PageImpl<>(r.itens(), pagina, r.total());
        }, ContratacaoMapeador::paraResposta);
    }

    @GetMapping("/{id}/")
    public ContratacaoResponse detalhar(@AuthenticationPrincipal Usuario atual, @PathVariable UUID id) {
        return ContratacaoMapeador.paraResposta(detalhar.executar(id, atual.getId()));
    }

    @PostMapping("/")
    public ResponseEntity<ContratacaoResponse> criar(@AuthenticationPrincipal Usuario atual,
            @RequestBody Map<String, Object> corpo) {
        var resultado = criar.executar(new CriarContratacao.Comando(
                comoTexto(corpo.get("servico")), atual.getId(), comoTexto(corpo.get("mensagem"))));
        return ResponseEntity.status(HttpStatus.CREATED).body(ContratacaoMapeador.paraResposta(resultado));
    }

    @PostMapping("/{id}/aceitar/")
    public ContratacaoResponse aceitar(@AuthenticationPrincipal Usuario atual, @PathVariable UUID id) {
        return agir(atual, id, Acao.ACEITAR);
    }

    @PostMapping("/{id}/recusar/")
    public ContratacaoResponse recusar(@AuthenticationPrincipal Usuario atual, @PathVariable UUID id) {
        return agir(atual, id, Acao.RECUSAR);
    }

    @PostMapping("/{id}/concluir/")
    public ContratacaoResponse concluir(@AuthenticationPrincipal Usuario atual, @PathVariable UUID id) {
        return agir(atual, id, Acao.CONCLUIR);
    }

    @PostMapping("/{id}/cancelar/")
    public ContratacaoResponse cancelar(@AuthenticationPrincipal Usuario atual, @PathVariable UUID id) {
        return agir(atual, id, Acao.CANCELAR);
    }

    /** O cliente avalia um pedido concluído: {"nota": 1 a 5, "comentario": "..."}. Responde 201. */
    @PostMapping("/{id}/avaliar/")
    public ResponseEntity<ContratacaoResponse> avaliar(@AuthenticationPrincipal Usuario atual,
            @PathVariable UUID id, @RequestBody(required = false) Map<String, Object> corpo) {
        Map<String, Object> dados = corpo == null ? Map.of() : corpo;
        var resultado = avaliar.executar(new AvaliarContratacao.Comando(
                id, atual.getId(), comoTexto(dados.get("nota")), comoTexto(dados.get("comentario"))));
        return ResponseEntity.status(HttpStatus.CREATED).body(ContratacaoMapeador.paraResposta(resultado));
    }

    private ContratacaoResponse agir(Usuario atual, UUID id, Acao acao) {
        return ContratacaoMapeador.paraResposta(
                executarAcao.executar(new ExecutarAcao.Comando(id, atual.getId(), acao)));
    }

    /** Valor do JSON como texto (null quando não foi enviado). A validação de verdade é do domínio. */
    private static String comoTexto(Object valor) {
        return valor == null ? null : valor.toString();
    }

    /** Traduz as violações de regra do domínio para o formato de erro da API (404, 403 ou 400). */
    @ExceptionHandler(ContratacaoExcecao.class)
    ResponseEntity<Map<String, Object>> regraViolada(ContratacaoExcecao e) {
        return switch (e.tipo()) {
            case NAO_ENCONTRADA -> ResponseEntity.status(404).body(ErroHandler.corpo(404, null, null));
            case SEM_PERMISSAO -> ResponseEntity.status(403).body(ErroHandler.corpo(403, e.getMessage(), null));
            case INVALIDA -> {
                Validador v = new Validador();
                e.erros().forEach(erro -> {
                    if (erro.textoSimples()) {
                        v.erroTexto(erro.campo(), erro.mensagem());
                    } else {
                        v.erro(erro.campo(), erro.mensagem());
                    }
                });
                yield ResponseEntity.status(400).body(ErroHandler.corpo(400, "Erro de validacao", v.erros()));
            }
        };
    }
}
