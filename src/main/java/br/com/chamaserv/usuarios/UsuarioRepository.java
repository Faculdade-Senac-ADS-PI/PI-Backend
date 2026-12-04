package br.com.chamaserv.usuarios;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByUsername(String username);

    boolean existsByUsernameIgnoreCase(String username);

    /** Procura pelo e-mail ou username sem diferenciar maiúsculas; o mais antigo vem primeiro. */
    @Query("""
            select u from Usuario u
            where lower(u.email) = lower(:identificador) or lower(u.username) = lower(:identificador)
            order by u.dateJoined asc
            """)
    List<Usuario> buscarPorIdentificador(@Param("identificador") String identificador);

    /** Quantidade de serviços ativos publicados pelo usuário. */
    @Query(value = "select count(*) from servicos where usuario_id = :id and ativo", nativeQuery = true)
    long contarServicosAtivos(@Param("id") UUID id);

    /** Desativa todos os serviços do usuário (usado na exclusão de conta). */
    @Modifying
    @Query(value = "update servicos set ativo = false where usuario_id = :id", nativeQuery = true)
    int desativarServicos(@Param("id") UUID id);
}
