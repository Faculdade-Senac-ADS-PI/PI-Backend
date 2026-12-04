package br.com.chamaserv.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import br.com.chamaserv.TesteApi;

/** O comando de demonstração: cria os perfis, é idempotente e remove só o que criou. */
class PopularDemoTest extends TesteApi {

    @Autowired
    PopularDemo demo;

    @Test
    void criaSeisPerfisQueAparecemNoCatalogo() throws Exception {
        assertThat(demo.popular()).isEqualTo(6);

        mvc.perform(get("/api/v1/profissionais/").param("page_size", "100"))
                .andExpect(jsonPath("$.count").value(6))
                .andExpect(jsonPath("$.results[*].nome", hasItems("Carlos Pereira", "João Almeida", "Laura Fernandes")))
                .andExpect(jsonPath("$.results[?(@.nome=='Paulo Dias')].preco_minimo").value("60.00"));
        mvc.perform(get("/api/v1/estatisticas/"))
                .andExpect(jsonPath("$.profissionais").value(6))
                .andExpect(jsonPath("$.servicos").value(11));
    }

    @Test
    void rodarDeNovoNaoDuplica() {
        assertThat(demo.popular()).isEqualTo(6);
        assertThat(demo.popular()).isZero();
        assertThat(jdbc.queryForObject("select count(*) from servicos", Integer.class)).isEqualTo(11);
    }

    @Test
    void contasDemoNaoTemSenhaUtilizavel() {
        demo.popular();
        var usuario = usuarios.buscarPorIdentificador("carlos.pereira@demo.chamaserv.local").getFirst();
        assertThat(usuario.getPassword()).startsWith("!");
        assertThat(encoder.matches("qualquer-coisa", usuario.getPassword())).isFalse();
    }

    @Test
    void removerApagaSoOsPerfisDeDemonstracao() {
        criarUsuario("real", "real@email.com");
        demo.popular();

        assertThat(demo.remover()).isEqualTo(17); // 11 serviços + 6 usuários
        assertThat(jdbc.queryForObject("select count(*) from usuarios", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from servicos", Integer.class)).isZero();
    }
}
