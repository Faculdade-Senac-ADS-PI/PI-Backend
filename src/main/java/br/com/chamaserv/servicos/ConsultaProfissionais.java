package br.com.chamaserv.servicos;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Consultas do catálogo público de profissionais. Usa SQL porque junta serviços, contratações
 * e avaliações para calcular, de uma vez, a nota média, os totais e o preço mínimo de cada
 * profissional (e ainda ordenar por esses números).
 *
 * Um profissional do catálogo é um usuário ativo, do tipo profissional ou empresa,
 * com pelo menos um serviço ativo.
 */
@Repository
public class ConsultaProfissionais {

    /** Um profissional do catálogo com os seus números. notaMedia e precoMinimo são null quando não há dados. */
    public record Linha(UUID id, BigDecimal precoMinimo, Double notaMedia, long totalAvaliacoes, long totalConcluidos) {
    }

    /** Uma avaliação recebida. Guarda a CHAVE da foto do cliente; a URL é montada depois. */
    public record AvaliacaoLinha(long id, int nota, String comentario, Instant criadoEm,
            String clienteNome, String clienteFoto, String servicoTitulo) {
    }

    /** Filtros da busca (valores vazios significam "sem filtro"). */
    public record Filtro(String categoria, String cidade, String busca, double notaMinima, String ordenacao) {
    }

    private static final String BASE = """
            SELECT u.id,
                   (SELECT min(s.preco) FROM servicos s
                     WHERE s.usuario_id = u.id AND s.ativo AND s.preco IS NOT NULL) AS preco_minimo,
                   av.nota_media AS nota_media,
                   COALESCE(av.total, 0) AS total_avaliacoes,
                   COALESCE(co.total, 0) AS total_concluidos
              FROM usuarios u
              LEFT JOIN (SELECT c.profissional_id,
                                CAST(avg(a.nota) AS double precision) AS nota_media,
                                count(*) AS total
                           FROM avaliacoes a JOIN contratacoes c ON c.id = a.contratacao_id
                          GROUP BY c.profissional_id) av ON av.profissional_id = u.id
              LEFT JOIN (SELECT profissional_id, count(*) AS total
                           FROM contratacoes WHERE status = 'concluida'
                          GROUP BY profissional_id) co ON co.profissional_id = u.id
             WHERE u.is_active
               AND u.tipo_usuario IN ('profissional', 'empresa')
               AND EXISTS (SELECT 1 FROM servicos s WHERE s.usuario_id = u.id AND s.ativo)
            """;

    /** Ordenações aceitas (?ordering=). Quem não tem nota ou preço vai para o fim. */
    private static final Map<String, String> ORDENACOES = Map.of(
            "relevancia", "total_avaliacoes DESC, nota_media DESC NULLS LAST, u.date_joined DESC",
            "nota", "nota_media DESC NULLS LAST, total_avaliacoes DESC",
            "preco", "preco_minimo ASC NULLS LAST",
            "-preco", "preco_minimo DESC NULLS LAST",
            "recentes", "u.date_joined DESC");

    private static final RowMapper<Linha> LINHA = (ResultSet rs, int n) -> {
        double nota = rs.getDouble("nota_media");
        Double notaMedia = rs.wasNull() ? null : nota;
        return new Linha(rs.getObject("id", UUID.class), rs.getBigDecimal("preco_minimo"), notaMedia,
                rs.getLong("total_avaliacoes"), rs.getLong("total_concluidos"));
    };

    private final NamedParameterJdbcTemplate jdbc;

    public ConsultaProfissionais(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Page<Linha> buscar(Filtro filtro, Pageable pagina) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String where = condicoes(filtro, params);
        String pedida = filtro.ordenacao() == null || filtro.ordenacao().isEmpty() ? "relevancia" : filtro.ordenacao();
        String ordem = ORDENACOES.getOrDefault(pedida, ORDENACOES.get("relevancia"));

        Long total = jdbc.queryForObject("SELECT count(*) FROM (" + BASE + where + ") t", params, Long.class);
        params.addValue("limite", pagina.getPageSize());
        params.addValue("deslocamento", pagina.getOffset());
        // u.id no fim só garante uma ordem estável entre páginas.
        List<Linha> linhas = jdbc.query(
                BASE + where + " ORDER BY " + ordem + ", u.id LIMIT :limite OFFSET :deslocamento", params, LINHA);
        return new PageImpl<>(linhas, pagina, total == null ? 0 : total);
    }

    public Optional<Linha> buscarPorId(UUID id) {
        return jdbc.query(BASE + " AND u.id = :id", new MapSqlParameterSource("id", id), LINHA).stream().findFirst();
    }

    /** Monta os filtros da busca. As partes variáveis entram como parâmetros (nunca concatenadas). */
    private static String condicoes(Filtro f, MapSqlParameterSource params) {
        StringBuilder sql = new StringBuilder();
        if (f.categoria() != null) {
            sql.append("""
                     AND EXISTS (SELECT 1 FROM servicos s JOIN categorias c ON c.id = s.categoria_id
                                  WHERE s.usuario_id = u.id AND s.ativo AND c.slug = :categoria)
                    """);
            params.addValue("categoria", f.categoria());
        }
        if (f.cidade() != null) {
            sql.append("""
                     AND (u.endereco ILIKE :cidade
                          OR EXISTS (SELECT 1 FROM servicos s
                                      WHERE s.usuario_id = u.id AND s.ativo AND s.localizacao ILIKE :cidade))
                    """);
            params.addValue("cidade", contem(f.cidade()));
        }
        if (f.busca() != null) {
            sql.append("""
                     AND (u.first_name ILIKE :busca OR u.last_name ILIKE :busca
                          OR u.profissao ILIKE :busca OR u.bio ILIKE :busca
                          OR EXISTS (SELECT 1 FROM servicos s
                                      WHERE s.usuario_id = u.id AND s.ativo
                                        AND (s.titulo ILIKE :busca OR s.descricao ILIKE :busca)))
                    """);
            params.addValue("busca", contem(f.busca()));
        }
        if (f.notaMinima() > 0) {
            // Compara com a média sem arredondar; quem não tem avaliação fica de fora.
            sql.append(" AND av.nota_media >= :notaMinima ");
            params.addValue("notaMinima", f.notaMinima());
        }
        return sql.toString();
    }

    /** "Contém, sem diferenciar maiúsculas": % e _ digitados pelo usuário valem como texto comum. */
    private static String contem(String texto) {
        return "%" + texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    // --------------------------------------------------- perfil e estatísticas

    /** As avaliações recebidas mais recentes, da mais nova para a mais antiga. */
    public List<AvaliacaoLinha> ultimasAvaliacoes(UUID profissionalId, int limite) {
        return jdbc.query("""
                SELECT a.id, a.nota, a.comentario, a.criado_em,
                       cl.first_name AS cliente_nome, cl.foto_perfil AS cliente_foto, s.titulo AS servico_titulo
                  FROM avaliacoes a
                  JOIN contratacoes c ON c.id = a.contratacao_id
                  JOIN usuarios cl ON cl.id = c.cliente_id
                  JOIN servicos s ON s.id = c.servico_id
                 WHERE c.profissional_id = :id
                 ORDER BY a.criado_em DESC, a.id DESC
                 LIMIT :limite
                """,
                new MapSqlParameterSource("id", profissionalId).addValue("limite", limite),
                (rs, n) -> new AvaliacaoLinha(rs.getLong("id"), rs.getInt("nota"), rs.getString("comentario"),
                        rs.getObject("criado_em", OffsetDateTime.class).toInstant(),
                        rs.getString("cliente_nome"), rs.getString("cliente_foto"), rs.getString("servico_titulo")));
    }

    /** Quantas avaliações o profissional recebeu de cada nota (1 a 5). */
    public Map<Integer, Long> distribuicaoDeNotas(UUID profissionalId) {
        Map<Integer, Long> contagem = new LinkedHashMap<>();
        jdbc.query("""
                SELECT a.nota, count(*) AS total
                  FROM avaliacoes a JOIN contratacoes c ON c.id = a.contratacao_id
                 WHERE c.profissional_id = :id
                 GROUP BY a.nota
                """,
                new MapSqlParameterSource("id", profissionalId),
                (RowMapper<Void>) (rs, n) -> {
                    contagem.put(rs.getInt("nota"), rs.getLong("total"));
                    return null;
                });
        return contagem;
    }

    public long contarProfissionais() {
        Long total = jdbc.queryForObject("SELECT count(*) FROM (" + BASE + ") t", new MapSqlParameterSource(), Long.class);
        return total == null ? 0 : total;
    }

    public long contarServicosAtivos() {
        Long total = jdbc.queryForObject("""
                SELECT count(*) FROM servicos s JOIN usuarios u ON u.id = s.usuario_id
                 WHERE s.ativo AND u.is_active
                """, new MapSqlParameterSource(), Long.class);
        return total == null ? 0 : total;
    }

    public long contarContratacoesConcluidas() {
        Long total = jdbc.queryForObject("SELECT count(*) FROM contratacoes WHERE status = 'concluida'",
                new MapSqlParameterSource(), Long.class);
        return total == null ? 0 : total;
    }

    /** Total de avaliações e a média geral (null quando não há avaliações). */
    public record ResumoAvaliacoes(long total, Double media) {
    }

    public ResumoAvaliacoes resumoDasAvaliacoes() {
        return jdbc.queryForObject(
                "SELECT count(*) AS total, CAST(avg(nota) AS double precision) AS media FROM avaliacoes",
                new MapSqlParameterSource(), (rs, n) -> {
                    // wasNull() refere-se à ÚLTIMA coluna lida, então precisa vir logo depois do getDouble.
                    double lida = rs.getDouble("media");
                    Double media = rs.wasNull() ? null : lida;
                    return new ResumoAvaliacoes(rs.getLong("total"), media);
                });
    }
}
