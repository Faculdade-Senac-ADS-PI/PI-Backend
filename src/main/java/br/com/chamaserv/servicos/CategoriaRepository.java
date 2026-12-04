package br.com.chamaserv.servicos;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    List<Categoria> findAllByOrderByNomeAsc();

    boolean existsBySlug(String slug);

    Optional<Categoria> findBySlug(String slug);

    /** Cada linha: {categoria_id, total de serviços ativos}. */
    @Query(value = "select categoria_id, count(*) from servicos where ativo group by categoria_id",
            nativeQuery = true)
    List<Object[]> contarServicosPorCategoria();

    /** Cada linha: {categoria_id, total de profissionais com serviço ativo e conta ativa}. */
    @Query(value = """
            select s.categoria_id, count(distinct s.usuario_id)
            from servicos s join usuarios u on u.id = s.usuario_id
            where s.ativo and u.is_active
            group by s.categoria_id
            """, nativeQuery = true)
    List<Object[]> contarProfissionaisPorCategoria();
}
