package br.com.chamaserv.core;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import br.com.chamaserv.TesteApi;

class CoreTest extends TesteApi {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void healthResponde200() throws Exception {
        mvc.perform(get("/api/v1/health/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void rotaInexistenteSemLoginResponde401() throws Exception {
        // Só as rotas públicas são abertas; o resto pede login antes de dizer se existe.
        mvc.perform(get("/api/v1/nada-aqui/")).andExpect(status().isUnauthorized());
    }

    @Test
    void rotaInexistenteResponde404SemMensagem() throws Exception {
        mvc.perform(get("/api/v1/nada-aqui/").with(como(criarUsuario("ana", "ana@email.com"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value(true))
                .andExpect(jsonPath("$.status_code").value(404))
                .andExpect(jsonPath("$.mensagem").doesNotExist());
    }

    @Test
    void metodoNaoPermitidoUsaOEnvelopePadrao() throws Exception {
        mvc.perform(post("/api/v1/health/"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.erro").value(true))
                .andExpect(jsonPath("$.status_code").value(405))
                .andExpect(jsonPath("$.mensagem").value("Método \"POST\" não é permitido."));
    }

    @Test
    void migracaoCriaAsOitoCategoriasPadrao() {
        Integer total = jdbc.queryForObject("select count(*) from categorias", Integer.class);
        assertThat(total).isEqualTo(8);
        String slugs = jdbc.queryForObject(
                "select string_agg(slug, ',' order by slug) from categorias", String.class);
        assertThat(slugs).isEqualTo(
                "eletrica,eletronicos,hidraulica,informatica,limpeza,marcenaria,pintura,reformas");
    }
}
