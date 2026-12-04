package br.com.chamaserv.servicos;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.chamaserv.core.ErroApi;
import br.com.chamaserv.servicos.dto.CategoriaResponse;

@Service
public class CategoriaService {

    private final CategoriaRepository categorias;

    public CategoriaService(CategoriaRepository categorias) {
        this.categorias = categorias;
    }

    /** Todas as categorias, em ordem alfabética, com os contadores de serviços e profissionais. */
    @Transactional(readOnly = true)
    public List<CategoriaResponse> listar() {
        Map<Long, Long> servicos = contar(categorias.contarServicosPorCategoria());
        Map<Long, Long> profissionais = contar(categorias.contarProfissionaisPorCategoria());
        return categorias.findAllByOrderByNomeAsc().stream()
                .map(c -> resposta(c, servicos.getOrDefault(c.getId(), 0L), profissionais.getOrDefault(c.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoriaResponse detalhar(Long id) {
        Categoria categoria = categorias.findById(id).orElseThrow(ErroApi::naoEncontrado);
        long servicos = contar(categorias.contarServicosPorCategoria()).getOrDefault(id, 0L);
        long profissionais = contar(categorias.contarProfissionaisPorCategoria()).getOrDefault(id, 0L);
        return resposta(categoria, servicos, profissionais);
    }

    /** Cria uma categoria gerando o slug a partir do nome (-2, -3... se já existir). */
    @Transactional
    public Categoria criar(String nome, String descricao, String icone) {
        Categoria categoria = new Categoria();
        categoria.setNome(nome);
        categoria.setDescricao(descricao == null ? "" : descricao);
        categoria.setIcone(icone == null ? "" : icone);

        String base = slugify(nome);
        base = base.length() > 55 ? base.substring(0, 55) : base;
        if (base.isEmpty()) {
            base = "categoria";
        }
        String slug = base;
        int n = 2;
        while (categorias.existsBySlug(slug)) {
            slug = base + "-" + n++;
        }
        categoria.setSlug(slug);
        return categorias.saveAndFlush(categoria);
    }

    /** Igual ao slugify do Django: sem acentos, minúsculo, só letras, números e hífens. */
    static String slugify(String texto) {
        String semAcento = Normalizer.normalize(texto, Normalizer.Form.NFKD).replaceAll("\\p{M}", "");
        return semAcento.toLowerCase()
                .replaceAll("[^\\w\\s-]", "")
                .strip()
                .replaceAll("[-\\s]+", "-")
                .replaceAll("^[-_]+|[-_]+$", "");
    }

    private static CategoriaResponse resposta(Categoria c, long servicos, long profissionais) {
        return new CategoriaResponse(c.getId(), c.getSlug(), c.getNome(), c.getDescricao(), c.getIcone(),
                servicos, profissionais);
    }

    private static Map<Long, Long> contar(List<Object[]> linhas) {
        Map<Long, Long> mapa = new HashMap<>();
        for (Object[] linha : linhas) {
            mapa.put(((Number) linha[0]).longValue(), ((Number) linha[1]).longValue());
        }
        return mapa;
    }
}
