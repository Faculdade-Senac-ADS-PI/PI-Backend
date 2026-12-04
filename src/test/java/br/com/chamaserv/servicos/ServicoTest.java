package br.com.chamaserv.servicos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import br.com.chamaserv.TesteApi;
import br.com.chamaserv.usuarios.TipoUsuario;
import br.com.chamaserv.usuarios.Usuario;

/** API de serviços (porta de ServicoAPITests do Django, mais os cenários novos da migração). */
class ServicoTest extends TesteApi {

    private static final String URL = "/api/v1/servicos/";

    @Autowired
    JdbcTemplate jdbc;

    Usuario dono;
    Usuario outro;
    Categoria eletrica;
    Categoria pintura;
    Servico tomadas;
    Servico inativo;

    @BeforeEach
    void preparar() {
        dono = criarUsuario("dono", "dono@email.com");
        outro = criarUsuario("outro", "outro@email.com");
        eletrica = categorias.criar("Eletricista", "", "");
        pintura = categorias.criar("Pintor", "", "");
        tomadas = criarServico(dono, "Instalacao de tomadas", "Instalacao e troca de tomadas residenciais",
                eletrica, "120", "Fortaleza, CE", true);
        criarServico(dono, "Pintura de apartamento", "Pintura interna completa", pintura, "1500", "Caucaia, CE", true);
        inativo = criarServico(dono, "Servico inativo", "Nao deve aparecer na busca publica",
                eletrica, "50", "Fortaleza, CE", false);
    }

    @Test
    void visitanteListaServicosMasNaoPublica() throws Exception {
        mvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[*].titulo", hasItems("Instalacao de tomadas")));

        postJson(URL, mapa("titulo", "X", "descricao", "Y", "categoria", eletrica.getId(), "preco", 10))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meusServicosExigeLogin() throws Exception {
        mvc.perform(get(URL).param("meus", "true"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").value("Entre na sua conta para ver os seus servicos."));
    }

    @Test
    void clienteNaoPodePublicarServico() throws Exception {
        Usuario cliente = criarUsuario("cli", "cli@email.com", TipoUsuario.CLIENTE, "Cli");
        postJson(URL, mapa("titulo", "Teste", "descricao", "Teste", "categoria", eletrica.getId(), "preco", 10), cliente)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").value("Apenas profissionais e empresas podem publicar servicos."));
    }

    @Test
    void ct03ListagemExibeSomenteAtivos() throws Exception {
        getComo(URL, outro)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.results[*].titulo",
                        containsInAnyOrder("Instalacao de tomadas", "Pintura de apartamento")));
    }

    @Test
    void ct03FiltroPorCategoria() throws Exception {
        mvc.perform(get(URL).param("categoria", String.valueOf(pintura.getId())))
                .andExpect(jsonPath("$.results[*].titulo", contains("Pintura de apartamento")));
    }

    @Test
    void ct03FiltroPorFaixaDePreco() throws Exception {
        mvc.perform(get(URL).param("preco_min", "100").param("preco_max", "200"))
                .andExpect(jsonPath("$.results[*].titulo", contains("Instalacao de tomadas")));
    }

    @Test
    void ct03FiltroPorLocalizacao() throws Exception {
        mvc.perform(get(URL).param("localizacao", "caucaia"))
                .andExpect(jsonPath("$.results[*].titulo", contains("Pintura de apartamento")));
    }

    @Test
    void buscaTextual() throws Exception {
        mvc.perform(get(URL).param("search", "tomadas"))
                .andExpect(jsonPath("$.results[*].titulo", contains("Instalacao de tomadas")));
        // Todas as palavras precisam aparecer (no título ou na descrição).
        mvc.perform(get(URL).param("search", "pintura completa"))
                .andExpect(jsonPath("$.results[*].titulo", contains("Pintura de apartamento")));
        mvc.perform(get(URL).param("search", "pintura tomadas"))
                .andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void buscaTrataPorcentoEUnderlineComoTextoComum() throws Exception {
        mvc.perform(get(URL).param("search", "%")).andExpect(jsonPath("$.count").value(0));
        mvc.perform(get(URL).param("search", "_")).andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void filtroInvalidoVoltaComErro() throws Exception {
        mvc.perform(get(URL).param("categoria", "abc").param("autor", "nao-e-uuid").param("tipo_preco", "x"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.categoria[0]").value("Informe um número."))
                .andExpect(jsonPath("$.detalhes.autor[0]").value("Informe um UUID válido."))
                .andExpect(jsonPath("$.detalhes.tipo_preco[0]").exists());
    }

    @Test
    void filtroPorTipoDePrecoEAutor() throws Exception {
        criarServico(outro, "Consultoria", "Hora de consultoria", pintura, null, "Recife", true);
        mvc.perform(get(URL).param("tipo_preco", "a_combinar"))
                .andExpect(jsonPath("$.results[*].titulo", contains("Consultoria")));
        mvc.perform(get(URL).param("autor", outro.getId().toString()))
                .andExpect(jsonPath("$.results[*].titulo", contains("Consultoria")));
    }

    @Test
    void ordenacaoPorPreco() throws Exception {
        mvc.perform(get(URL).param("ordering", "preco"))
                .andExpect(jsonPath("$.results[*].titulo", contains("Instalacao de tomadas", "Pintura de apartamento")));
        mvc.perform(get(URL).param("ordering", "-preco"))
                .andExpect(jsonPath("$.results[*].titulo", contains("Pintura de apartamento", "Instalacao de tomadas")));
        // Campo desconhecido é ignorado (cai na ordem padrão: mais recente primeiro).
        mvc.perform(get(URL).param("ordering", "senha")).andExpect(status().isOk());
    }

    @Test
    void listagemTrazAutorEPrecoNoFormatoDoSite() throws Exception {
        mvc.perform(get(URL).param("search", "tomadas"))
                .andExpect(jsonPath("$.results[0].categoria").value("Eletricista"))
                .andExpect(jsonPath("$.results[0].preco").value("120.00"))
                .andExpect(jsonPath("$.results[0].preco_formatado").value("R$ 120,00"))
                .andExpect(jsonPath("$.results[0].tipo_preco").value("fixo"))
                .andExpect(jsonPath("$.results[0].autor.id").value(dono.getId().toString()))
                .andExpect(jsonPath("$.results[0].autor.nome").value("dono"))
                .andExpect(jsonPath("$.results[0].autor.foto_perfil").value(nullValue()));
    }

    @Test
    void paginacaoNoFormatoDoDrf() throws Exception {
        for (int i = 0; i < 3; i++) {
            criarServico(dono, "Extra " + i, "extra", pintura, "10", "", true);
        }
        mvc.perform(get(URL + "?page_size=2"))
                .andExpect(jsonPath("$.count").value(5))
                .andExpect(jsonPath("$.total_pages").value(3))
                .andExpect(jsonPath("$.current_page").value(1))
                .andExpect(jsonPath("$.previous").value(nullValue()))
                .andExpect(jsonPath("$.next").value(endsWith("/api/v1/servicos/?page_size=2&page=2")))
                .andExpect(jsonPath("$.results.length()").value(2));
        mvc.perform(get(URL + "?page_size=2&page=3"))
                .andExpect(jsonPath("$.results.length()").value(1))
                .andExpect(jsonPath("$.next").value(nullValue()))
                .andExpect(jsonPath("$.previous").value(endsWith("/api/v1/servicos/?page_size=2&page=2")));
        mvc.perform(get(URL + "?page_size=2&page=last"))
                .andExpect(jsonPath("$.current_page").value(3));
        mvc.perform(get(URL + "?page=9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Página inválida."));
    }

    @Test
    void publicarServicoVinculaAoUsuarioLogado() throws Exception {
        postJson(URL, mapa("titulo", "Faxina residencial", "descricao", "Limpeza completa",
                "categoria", eletrica.getId(), "preco", "150.00", "tipo_preco", "fixo",
                "localizacao", "Fortaleza, CE"), outro)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.categoria").value(eletrica.getId()))
                .andExpect(jsonPath("$.categoria_nome").value("Eletricista"))
                .andExpect(jsonPath("$.preco").value("150.00"))
                .andExpect(jsonPath("$.autor.id").value(outro.getId().toString()))
                .andExpect(jsonPath("$.autor.quantidade_servicos").value(1));
    }

    @Test
    void servicoAcombinarNaoTemPreco() throws Exception {
        postJson(URL, mapa("titulo", "Consultoria", "descricao", "x", "categoria", eletrica.getId(),
                "tipo_preco", "a_combinar", "preco", null), outro)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.preco").value(nullValue()))
                .andExpect(jsonPath("$.preco_formatado").value("A combinar"));
        postJson(URL, mapa("titulo", "Consultoria", "descricao", "x", "categoria", eletrica.getId(),
                "tipo_preco", "a_combinar", "preco", "10.00"), outro)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.preco[0]").value("Preco deve ser vazio quando o tipo e 'a combinar'."));
    }

    @Test
    void precoFixoExigePreco() throws Exception {
        postJson(URL, mapa("titulo", "X", "descricao", "x", "categoria", eletrica.getId()), outro)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.preco[0]").value("Preco e obrigatorio quando o tipo e 'fixo'."));
    }

    @Test
    void precoNegativoRejeitado() throws Exception {
        postJson(URL, mapa("titulo", "Preco invalido", "descricao", "x", "categoria", eletrica.getId(),
                "preco", "-10.00"), outro)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.preco[0]")
                        .value("Certifique-se de que este valor seja maior ou igual a 0."));
    }

    @Test
    void camposObrigatoriosECategoriaInexistente() throws Exception {
        postJson(URL, mapa(), outro)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.titulo[0]").value("Este campo é obrigatório."))
                .andExpect(jsonPath("$.detalhes.descricao[0]").value("Este campo é obrigatório."))
                .andExpect(jsonPath("$.detalhes.categoria[0]").value("Este campo é obrigatório."));
        postJson(URL, mapa("titulo", "X", "descricao", "x", "categoria", 99999, "preco", "1"), outro)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.categoria[0]").value("Pk inválido \"99999\" - objeto não existe."));
    }

    @Test
    void ct04EditarServicoDeOutroUsuarioRetorna403() throws Exception {
        patchJson(URL + tomadas.getId() + "/", mapa("titulo", "Invadido"), outro)
                .andExpect(status().isForbidden());
    }

    @Test
    void ct04ExcluirServicoDeOutroUsuarioRetorna403() throws Exception {
        deleteComo(URL + tomadas.getId() + "/", outro).andExpect(status().isForbidden());
        assertThat(servicos.existsById(tomadas.getId())).isTrue();
    }

    @Test
    void donoPodeEditarOProprioServico() throws Exception {
        patchJson(URL + tomadas.getId() + "/", mapa("preco", "130.00"), dono)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preco").value("130.00"))
                .andExpect(jsonPath("$.titulo").value("Instalacao de tomadas"));
    }

    @Test
    void patchParcialNaoPrecisaReenviarOPreco() throws Exception {
        Servico consultoria = criarServico(dono, "Consultoria", "x", pintura, null, "", true);
        patchJson(URL + consultoria.getId() + "/", mapa("titulo", "Consultoria premium"), dono)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Consultoria premium"))
                .andExpect(jsonPath("$.tipo_preco").value("a_combinar"));
    }

    @Test
    void putExigeOsCamposObrigatorios() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put(URL + tomadas.getId() + "/")
                        .with(como(dono)).contentType("application/json")
                        .content(json.writeValueAsString(mapa("preco", "130.00"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.titulo[0]").value("Este campo é obrigatório."));
    }

    @Test
    void meusServicosIncluiInativos() throws Exception {
        getComo(URL + "?meus=true", dono)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(3))
                .andExpect(jsonPath("$.results[*].titulo", hasItems("Servico inativo")));
    }

    @Test
    void detalheEPublicoMasInativoSoParaODono() throws Exception {
        usuarios.saveAndFlush(dono);
        dono.setTelefone("85999990000");
        usuarios.saveAndFlush(dono);

        mvc.perform(get(URL + tomadas.getId() + "/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Instalacao de tomadas"))
                .andExpect(jsonPath("$.autor.telefone").value("85999990000"))
                .andExpect(jsonPath("$.autor.quantidade_servicos").value(2));

        mvc.perform(get(URL + inativo.getId() + "/")).andExpect(status().isNotFound());
        getComo(URL + inativo.getId() + "/", outro).andExpect(status().isNotFound());
        getComo(URL + inativo.getId() + "/", dono).andExpect(status().isOk());
    }

    @Test
    void idMalformadoOuInexistenteResponde404SemMensagem() throws Exception {
        mvc.perform(get(URL + "nao-e-uuid/")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").doesNotExist());
        mvc.perform(get(URL + java.util.UUID.randomUUID() + "/")).andExpect(status().isNotFound());
    }

    @Test
    void excluirServicoSemHistoricoApagaDeVerdade() throws Exception {
        deleteComo(URL + tomadas.getId() + "/", dono).andExpect(status().isNoContent());
        recarregar();
        assertThat(servicos.existsById(tomadas.getId())).isFalse();
    }

    @Test
    void servicoComHistoricoEDesativadoEmVezDeApagado() throws Exception {
        Usuario cliente = criarUsuario("cli", "cli@email.com", TipoUsuario.CLIENTE, "Cli");
        jdbc.update("insert into contratacoes (id, servico_id, cliente_id, profissional_id, mensagem) "
                        + "values (gen_random_uuid(), ?, ?, ?, 'Preciso de ajuda com isso')",
                tomadas.getId(), cliente.getId(), dono.getId());

        deleteComo(URL + tomadas.getId() + "/", dono).andExpect(status().isNoContent());
        recarregar();
        assertThat(servicos.findById(tomadas.getId()).orElseThrow().isAtivo()).isFalse();
        assertThat(jdbc.queryForObject("select count(*) from contratacoes", Integer.class)).isEqualTo(1);
    }

    @Test
    void servicoDeContaDesativadaSaiDaListagemPublica() throws Exception {
        dono.setAtivo(false);
        usuarios.saveAndFlush(dono);
        mvc.perform(get(URL)).andExpect(jsonPath("$.count").value(0));
    }

    // ------------------------------------------------------------- categorias

    @Test
    void categoriasSaoPublicasEVemSemPaginacao() throws Exception {
        mvc.perform(get("/api/v1/categorias/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].slug", hasItems("eletricista", "pintor", "eletrica", "hidraulica", "limpeza")))
                .andExpect(jsonPath("$.count").doesNotExist());
    }

    @Test
    void categoriasTrazemContadores() throws Exception {
        mvc.perform(get("/api/v1/categorias/" + eletrica.getId() + "/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Eletricista"))
                .andExpect(jsonPath("$.quantidade_servicos").value(1))
                .andExpect(jsonPath("$.quantidade_profissionais").value(1));
        mvc.perform(get("/api/v1/categorias/99999/")).andExpect(status().isNotFound());
    }

    @Test
    void categoriasSaoSomenteLeitura() throws Exception {
        postJson("/api/v1/categorias/", mapa("nome", "Nova")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/categorias/").with(como(dono)).contentType("application/json").content("{}"))
                .andExpect(status().isMethodNotAllowed());
    }
}
