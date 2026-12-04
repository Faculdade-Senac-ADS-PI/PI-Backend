package br.com.chamaserv.servicos;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.chamaserv.servicos.dto.CategoriaResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Categorias de serviços: público e somente leitura. A lista vem sem paginação (um array simples). */
@Tag(name = "categorias", description = "Categorias de serviços")
@RestController
@RequestMapping("/api/v1/categorias")
public class CategoriaController {

    private final CategoriaService categorias;

    public CategoriaController(CategoriaService categorias) {
        this.categorias = categorias;
    }

    @GetMapping("/")
    public List<CategoriaResponse> listar() {
        return categorias.listar();
    }

    @GetMapping("/{id}/")
    public CategoriaResponse detalhar(@PathVariable Long id) {
        return categorias.detalhar(id);
    }
}
