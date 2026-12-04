package br.com.chamaserv.servicos;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import br.com.chamaserv.TesteApi;
import br.com.chamaserv.usuarios.TipoUsuario;
import br.com.chamaserv.usuarios.Usuario;

/** Catálogo público de profissionais e estatísticas (porta de test_profissionais.py do Django). */
class ProfissionalTest extends TesteApi {

    private static final String URL = "/api/v1/profissionais/";

    Usuario carlos;
    Usuario marta;
    Usuario semServico;
    Usuario cliente;
    Servico servicoCarlos;

    @BeforeEach
    void preparar() {
        Categoria eletrica = categoria("eletrica");
        Categoria pintura = categoria("pintura");

        carlos = criarUsuario("carlos", "carlos@email.com", TipoUsuario.PROFISSIONAL, "Carlos");
        carlos.setLastName("Lima");
        carlos.setProfissao("Eletricista");
        carlos.setEndereco("Fortaleza, CE");
        carlos.setTelefone("85999990000");
        usuarios.saveAndFlush(carlos);

        marta = criarUsuario("marta", "marta@email.com", TipoUsuario.PROFISSIONAL, "Marta");
        marta.setEndereco("Caucaia, CE");
        usuarios.saveAndFlush(marta);

        semServico = criarUsuario("vazio", "vazio@email.com", TipoUsuario.PROFISSIONAL, "");
        cliente = criarUsuario("ana", "ana@email.com", TipoUsuario.CLIENTE, "Ana");

        servicoCarlos = criarServico(carlos, "Instalacao eletrica", "Tomadas e quadros", eletrica, "80",
                "Fortaleza, CE", true);
        criarServico(carlos, "Revisao de quadro", "Quadro de energia", eletrica, "200", "", true);
        criarServico(marta, "Pintura de sala", "Pintura interna", pintura, "500", "", true);

        // Uma contratação concluída e avaliada para o Carlos
        UUID contratacao = criarContratacaoSql(servicoCarlos, cliente, "concluida");
        criarAvaliacaoSql(contratacao, 4, "Muito bom");
    }

    @Test
    void listaPublicaSoComQuemTemServico() throws Exception {
        mvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.results[*].nome", containsInAnyOrder("Carlos Lima", "Marta")));
    }

    @Test
    void dadosDoCard() throws Exception {
        mvc.perform(get(URL).param("search", "carlos"))
                .andExpect(jsonPath("$.results[0].id").value(carlos.getId().toString()))
                .andExpect(jsonPath("$.results[0].nome").value("Carlos Lima"))
                .andExpect(jsonPath("$.results[0].tipo_usuario").value("profissional"))
                .andExpect(jsonPath("$.results[0].profissao").value("Eletricista"))
                .andExpect(jsonPath("$.results[0].cidade").value("Fortaleza, CE"))
                .andExpect(jsonPath("$.results[0].preco_minimo").value("80.00"))
                .andExpect(jsonPath("$.results[0].nota_media").value(4.0))
                .andExpect(jsonPath("$.results[0].total_avaliacoes").value(1))
                .andExpect(jsonPath("$.results[0].total_concluidos").value(1))
                .andExpect(jsonPath("$.results[0].total_servicos").value(2))
                .andExpect(jsonPath("$.results[0].categorias[*].slug", contains("eletrica")))
                .andExpect(jsonPath("$.results[0].categorias[0].icone").value("zap"))
                .andExpect(jsonPath("$.results[0].aceitando_pedidos").value(true))
                .andExpect(jsonPath("$.results[0].membro_desde").isNotEmpty())
                // Dados de contato não são públicos
                .andExpect(jsonPath("$.results[0].telefone").doesNotExist())
                .andExpect(jsonPath("$.results[0].email").doesNotExist());
    }

    @Test
    void semAvaliacoesANotaEhNula() throws Exception {
        mvc.perform(get(URL).param("categoria", "pintura"))
                .andExpect(jsonPath("$.results[0].nome").value("Marta"))
                .andExpect(jsonPath("$.results[0].nota_media").value(nullValue()))
                .andExpect(jsonPath("$.results[0].total_avaliacoes").value(0))
                // Sem profissão no perfil, usa o título do serviço mais antigo; cidade vem do endereço.
                .andExpect(jsonPath("$.results[0].profissao").value("Pintura de sala"))
                .andExpect(jsonPath("$.results[0].cidade").value("Caucaia, CE"));
    }

    @Test
    void filtros() throws Exception {
        mvc.perform(get(URL).param("categoria", "pintura")).andExpect(jsonPath("$.results[*].nome", contains("Marta")));
        mvc.perform(get(URL).param("cidade", "caucaia")).andExpect(jsonPath("$.results[*].nome", contains("Marta")));
        mvc.perform(get(URL).param("search", "quadro")).andExpect(jsonPath("$.results[*].nome", contains("Carlos Lima")));
        mvc.perform(get(URL).param("nota_min", "4")).andExpect(jsonPath("$.results[*].nome", contains("Carlos Lima")));
    }

    @Test
    void notaMinimaInvalidaEIgnorada() throws Exception {
        mvc.perform(get(URL).param("nota_min", "abc")).andExpect(jsonPath("$.count").value(2));
        mvc.perform(get(URL).param("nota_min", "4.5")).andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void buscaOlhaNomeProfissaoEOServico() throws Exception {
        mvc.perform(get(URL).param("search", "ELETRICISTA")).andExpect(jsonPath("$.results[*].nome", contains("Carlos Lima")));
        mvc.perform(get(URL).param("search", "pintura interna")).andExpect(jsonPath("$.results[*].nome", contains("Marta")));
        mvc.perform(get(URL).param("search", "%")).andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void ordenacaoPorPreco() throws Exception {
        mvc.perform(get(URL).param("ordering", "preco"))
                .andExpect(jsonPath("$.results[*].nome", contains("Carlos Lima", "Marta")));
        mvc.perform(get(URL).param("ordering", "-preco"))
                .andExpect(jsonPath("$.results[*].nome", contains("Marta", "Carlos Lima")));
    }

    @Test
    void ordenacaoPorNotaEPorRelevanciaPoemQuemNaoTemNotaNoFim() throws Exception {
        mvc.perform(get(URL).param("ordering", "nota"))
                .andExpect(jsonPath("$.results[*].nome", contains("Carlos Lima", "Marta")));
        mvc.perform(get(URL))
                .andExpect(jsonPath("$.results[*].nome", contains("Carlos Lima", "Marta")));
        // Opção desconhecida cai na relevância.
        mvc.perform(get(URL).param("ordering", "xyz")).andExpect(status().isOk());
    }

    @Test
    void servicoInativoEContaDesativadaTiramOProfissionalDoCatalogo() throws Exception {
        jdbc.update("update servicos set ativo = false where usuario_id = ?", marta.getId());
        mvc.perform(get(URL)).andExpect(jsonPath("$.results[*].nome", contains("Carlos Lima")));

        carlos.setAtivo(false);
        usuarios.saveAndFlush(carlos);
        mvc.perform(get(URL)).andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void paginacaoDoCatalogo() throws Exception {
        mvc.perform(get(URL + "?page_size=1"))
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.total_pages").value(2))
                .andExpect(jsonPath("$.results.length()").value(1));
        mvc.perform(get(URL + "?page_size=1&page=3")).andExpect(status().isNotFound());
    }

    @Test
    void detalheComServicosEAvaliacoes() throws Exception {
        mvc.perform(get(URL + carlos.getId() + "/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Carlos Lima"))
                .andExpect(jsonPath("$.servicos.length()").value(2))
                .andExpect(jsonPath("$.servicos[0].titulo").value("Instalacao eletrica"))
                .andExpect(jsonPath("$.servicos[0].categoria.slug").value("eletrica"))
                .andExpect(jsonPath("$.servicos[0].preco").value("80.00"))
                .andExpect(jsonPath("$.servicos[0].preco_formatado").value("R$ 80,00"))
                .andExpect(jsonPath("$.avaliacoes[0].nota").value(4))
                .andExpect(jsonPath("$.avaliacoes[0].comentario").value("Muito bom"))
                .andExpect(jsonPath("$.avaliacoes[0].servico").value("Instalacao eletrica"))
                // Avaliação pública mostra só o primeiro nome do cliente
                .andExpect(jsonPath("$.avaliacoes[0].cliente.nome").value("Ana"))
                .andExpect(jsonPath("$.distribuicao_notas.4").value(1))
                .andExpect(jsonPath("$.distribuicao_notas.5").value(0))
                .andExpect(jsonPath("$.distribuicao_notas.1").value(0))
                .andExpect(jsonPath("$.telefone").doesNotExist());
    }

    @Test
    void detalheMostraNoMaximoAsVinteAvaliacoesMaisRecentes() throws Exception {
        for (int i = 0; i < 22; i++) {
            UUID c = criarContratacaoSql(servicoCarlos, cliente, "concluida");
            criarAvaliacaoSql(c, 5, "Comentario " + i);
        }
        mvc.perform(get(URL + carlos.getId() + "/"))
                .andExpect(jsonPath("$.avaliacoes.length()").value(20))
                .andExpect(jsonPath("$.total_avaliacoes").value(23))
                .andExpect(jsonPath("$.distribuicao_notas.5").value(22));
    }

    @Test
    void clienteNaoApareceNoCatalogo() throws Exception {
        mvc.perform(get(URL + cliente.getId() + "/")).andExpect(status().isNotFound());
        mvc.perform(get(URL + semServico.getId() + "/")).andExpect(status().isNotFound());
        mvc.perform(get(URL + "nao-e-uuid/")).andExpect(status().isNotFound());
    }

    @Test
    void estatisticasReais() throws Exception {
        mvc.perform(get("/api/v1/estatisticas/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profissionais").value(2))
                .andExpect(jsonPath("$.servicos").value(3))
                .andExpect(jsonPath("$.contratacoes_concluidas").value(1))
                .andExpect(jsonPath("$.avaliacoes").value(1))
                .andExpect(jsonPath("$.nota_media").value(4.0));
    }

    @Test
    void estatisticasSemAvaliacoesTemNotaNula() throws Exception {
        jdbc.update("delete from avaliacoes");
        mvc.perform(get("/api/v1/estatisticas/"))
                .andExpect(jsonPath("$.avaliacoes").value(0))
                .andExpect(jsonPath("$.nota_media").value(nullValue()));
    }

    @Test
    void notaMediaArredondaComoOPython() {
        // round(4.25, 1) == 4.2 e round(4.35, 1) == 4.3 no Python (metade para o par, valor binário exato)
        org.assertj.core.api.Assertions.assertThat(ProfissionalService.arredondar(4.25)).isEqualTo(4.2);
        org.assertj.core.api.Assertions.assertThat(ProfissionalService.arredondar(4.35)).isEqualTo(4.3);
        org.assertj.core.api.Assertions.assertThat(ProfissionalService.arredondar(4.0 / 3 * 3)).isEqualTo(4.0);
        org.assertj.core.api.Assertions.assertThat(ProfissionalService.arredondar(null)).isNull();
    }
}
