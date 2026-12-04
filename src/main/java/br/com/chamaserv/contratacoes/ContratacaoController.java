package br.com.chamaserv.contratacoes;

import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.chamaserv.contratacoes.dto.ContratacaoResponse;
import br.com.chamaserv.core.Pagina;
import br.com.chamaserv.usuarios.Usuario;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

/** Pedidos de contratação. Todas as rotas exigem login. */
@Tag(name = "contratacoes", description = "Pedidos de contratação e avaliações")
@RestController
@RequestMapping("/api/v1/contratacoes")
public class ContratacaoController {

    private final ContratacaoService contratacoes;

    public ContratacaoController(ContratacaoService contratacoes) {
        this.contratacoes = contratacoes;
    }

    @GetMapping("/")
    public Pagina<ContratacaoResponse> listar(@AuthenticationPrincipal Usuario atual, HttpServletRequest requisicao) {
        return contratacoes.listar(atual, requisicao);
    }

    @GetMapping("/{id}/")
    public ContratacaoResponse detalhar(@AuthenticationPrincipal Usuario atual, @PathVariable UUID id) {
        return contratacoes.detalhar(atual, id);
    }

    @PostMapping("/")
    public ResponseEntity<ContratacaoResponse> criar(@AuthenticationPrincipal Usuario atual,
            @RequestBody Map<String, Object> corpo) {
        return ResponseEntity.status(HttpStatus.CREATED).body(contratacoes.criar(atual, corpo));
    }

    @PostMapping("/{id}/aceitar/")
    public ContratacaoResponse aceitar(@AuthenticationPrincipal Usuario atual, @PathVariable UUID id) {
        return contratacoes.executar(atual, id, Acao.ACEITAR);
    }

    @PostMapping("/{id}/recusar/")
    public ContratacaoResponse recusar(@AuthenticationPrincipal Usuario atual, @PathVariable UUID id) {
        return contratacoes.executar(atual, id, Acao.RECUSAR);
    }

    @PostMapping("/{id}/concluir/")
    public ContratacaoResponse concluir(@AuthenticationPrincipal Usuario atual, @PathVariable UUID id) {
        return contratacoes.executar(atual, id, Acao.CONCLUIR);
    }

    @PostMapping("/{id}/cancelar/")
    public ContratacaoResponse cancelar(@AuthenticationPrincipal Usuario atual, @PathVariable UUID id) {
        return contratacoes.executar(atual, id, Acao.CANCELAR);
    }

    /** O cliente avalia um pedido concluído: {"nota": 1 a 5, "comentario": "..."}. Responde 201. */
    @PostMapping("/{id}/avaliar/")
    public ResponseEntity<ContratacaoResponse> avaliar(@AuthenticationPrincipal Usuario atual,
            @PathVariable UUID id, @RequestBody(required = false) Map<String, Object> corpo) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(contratacoes.avaliar(atual, id, corpo == null ? Map.of() : corpo));
    }
}
