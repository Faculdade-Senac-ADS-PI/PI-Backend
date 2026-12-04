package br.com.chamaserv.servicos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import br.com.chamaserv.TesteApi;
import br.com.chamaserv.core.Fmt;
import br.com.chamaserv.usuarios.Usuario;

/** Categoria e Servico no banco (porta de test_models.py do Django). */
class ServicoModeloTest extends TesteApi {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void categoriaCriada() {
        Categoria c = categorias.criar("Desenvolvimento Web", "Criacao de sites e sistemas", "laptop");
        assertThat(categoriasRepo.existsById(c.getId())).isTrue();
        assertThat(c.getNome()).isEqualTo("Desenvolvimento Web");
    }

    @Test
    void slugGeradoAPartirDoNome() {
        Categoria c = categorias.criar("Desenvolvimento Web", "", "");
        assertThat(c.getSlug()).isEqualTo("desenvolvimento-web");
        // Nome diferente que gera o mesmo slug ganha um número no fim.
        Categoria outra = categorias.criar("Desenvolvimento-Web", "", "");
        assertThat(outra.getSlug()).isEqualTo("desenvolvimento-web-2");
    }

    @Test
    void slugTiraAcentosEPontuacao() {
        assertThat(CategoriaService.slugify("Elétrica & Iluminação!")).isEqualTo("eletrica-iluminacao");
        assertThat(CategoriaService.slugify("  Ar  Condicionado ")).isEqualTo("ar-condicionado");
    }

    @Test
    void categoriaNomeUnico() {
        categorias.criar("Desenvolvimento Web", "", "");
        assertThatThrownBy(() -> categorias.criar("Desenvolvimento Web", "", ""))
                .isInstanceOf(Exception.class);
    }

    private Servico servicoDeTeste(Usuario u, Categoria c) {
        return criarServico(u, "Criacao de site institucional", "Desenvolvimento de site responsivo",
                c, "2500.00", "Sao Paulo, SP", true);
    }

    @Test
    void servicoCriadoEVinculadoAoUsuario() {
        Usuario u = criarUsuario("joao.silva", "joao@email.com");
        Categoria c = categorias.criar("Desenvolvimento Web", "", "");
        Servico s = servicoDeTeste(u, c);
        assertThat(servicos.findById(s.getId())).isPresent();
        assertThat(s.getUsuario().getId()).isEqualTo(u.getId());
        assertThat(s.getCategoria().getId()).isEqualTo(c.getId());
        assertThat(usuarios.contarServicosAtivos(u.getId())).isEqualTo(1);
    }

    @Test
    void precoFormatadoEmReais() {
        assertThat(Fmt.preco(new BigDecimal("2500.00"))).isEqualTo("R$ 2.500,00");
        assertThat(Fmt.preco(new BigDecimal("1234567.5"))).isEqualTo("R$ 1.234.567,50");
        assertThat(Fmt.preco(null)).isEqualTo("A combinar");
        assertThat(Fmt.decimal(new BigDecimal("80"))).isEqualTo("80.00");
    }

    @Test
    void servicoInativoNaoContaNaQuantidadeDoUsuario() {
        Usuario u = criarUsuario("joao.silva", "joao@email.com");
        Categoria c = categorias.criar("Desenvolvimento Web", "", "");
        servicoDeTeste(u, c);
        criarServico(u, "Pausado", "x", c, "10", "", false);
        assertThat(usuarios.contarServicosAtivos(u.getId())).isEqualTo(1);
    }

    @Test
    void apagarOUsuarioApagaSeusServicos() {
        Usuario u = criarUsuario("joao.silva", "joao@email.com");
        servicoDeTeste(u, categorias.criar("Desenvolvimento Web", "", ""));
        // O banco apaga em cascata (ON DELETE CASCADE), sem passar pelo Hibernate.
        jdbc.update("delete from usuarios where id = ?", u.getId());
        assertThat(jdbc.queryForObject("select count(*) from servicos", Integer.class)).isZero();
    }
}
