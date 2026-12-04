package br.com.chamaserv.servicos;

import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.chamaserv.core.Pagina;
import br.com.chamaserv.servicos.dto.ServicoDetalheResponse;
import br.com.chamaserv.servicos.dto.ServicoListResponse;
import br.com.chamaserv.usuarios.Usuario;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Serviços publicados. Leitura é pública; criar exige login; editar e remover, só o dono.
 * Em rotas públicas o usuário logado (se houver) chega em "atual"; visitante chega como null.
 */
@Tag(name = "servicos", description = "Serviços publicados")
@RestController
@RequestMapping("/api/v1/servicos")
public class ServicoController {

    private final ServicoService servicos;

    public ServicoController(ServicoService servicos) {
        this.servicos = servicos;
    }

    @GetMapping("/")
    public Pagina<ServicoListResponse> listar(@AuthenticationPrincipal Usuario atual, HttpServletRequest requisicao) {
        return servicos.listar(atual, requisicao);
    }

    @GetMapping("/{id}/")
    public ServicoDetalheResponse detalhar(@AuthenticationPrincipal Usuario atual, @PathVariable UUID id) {
        return servicos.detalhar(atual, id);
    }

    @PostMapping("/")
    public ResponseEntity<ServicoDetalheResponse> criar(@AuthenticationPrincipal Usuario atual,
            @RequestBody Map<String, Object> corpo) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servicos.criar(atual, corpo));
    }

    @PatchMapping("/{id}/")
    public ServicoDetalheResponse editar(@AuthenticationPrincipal Usuario atual, @PathVariable UUID id,
            @RequestBody Map<String, Object> corpo) {
        return servicos.atualizar(atual, id, corpo, false);
    }

    @PutMapping("/{id}/")
    public ServicoDetalheResponse substituir(@AuthenticationPrincipal Usuario atual, @PathVariable UUID id,
            @RequestBody Map<String, Object> corpo) {
        return servicos.atualizar(atual, id, corpo, true);
    }

    @DeleteMapping("/{id}/")
    public ResponseEntity<Void> excluir(@AuthenticationPrincipal Usuario atual, @PathVariable UUID id) {
        servicos.excluir(atual, id);
        return ResponseEntity.noContent().build();
    }
}
