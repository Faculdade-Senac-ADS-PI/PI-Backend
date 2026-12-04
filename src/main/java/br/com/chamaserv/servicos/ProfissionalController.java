package br.com.chamaserv.servicos;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.chamaserv.core.Pagina;
import br.com.chamaserv.servicos.dto.EstatisticasResponse;
import br.com.chamaserv.servicos.dto.ProfissionalDetalheResponse;
import br.com.chamaserv.servicos.dto.ProfissionalResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

/** Catálogo público de profissionais e estatísticas da plataforma (somente leitura). */
@Tag(name = "profissionais", description = "Catálogo público e estatísticas")
@RestController
@RequestMapping("/api/v1")
public class ProfissionalController {

    private final ProfissionalService profissionais;

    public ProfissionalController(ProfissionalService profissionais) {
        this.profissionais = profissionais;
    }

    @GetMapping("/profissionais/")
    public Pagina<ProfissionalResponse> listar(HttpServletRequest requisicao) {
        return profissionais.listar(requisicao);
    }

    @GetMapping("/profissionais/{id}/")
    public ProfissionalDetalheResponse detalhar(@PathVariable UUID id) {
        return profissionais.detalhar(id);
    }

    @GetMapping("/estatisticas/")
    public EstatisticasResponse estatisticas() {
        return profissionais.estatisticas();
    }
}
