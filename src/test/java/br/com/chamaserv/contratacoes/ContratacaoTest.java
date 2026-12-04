package br.com.chamaserv.contratacoes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import br.com.chamaserv.TesteApi;
import br.com.chamaserv.servicos.Servico;
import br.com.chamaserv.usuarios.TipoUsuario;
import br.com.chamaserv.usuarios.Usuario;

/** Fluxo de contratação e avaliação (porta de ContratacaoTests do Django, mais os cenários novos). */
class ContratacaoTest extends TesteApi {

    private static final String URL = "/api/v1/contratacoes/";

    Usuario profissional;
    Usuario cliente;
    Usuario intruso;
    Servico servico;

    /** Mesmo padrão do Django: e-mail nome@email.com e primeiro nome com a inicial maiúscula. */
    private Usuario usuario(String nome, TipoUsuario tipo) {
        String primeiro = nome.substring(0, 1).toUpperCase() + nome.substring(1);
        return criarUsuario(nome, nome + "@email.com", tipo, primeiro);
    }

    @BeforeEach
    void preparar() {
        profissional = usuario("carlos", TipoUsuario.PROFISSIONAL);
        profissional.setTelefone("85999990000");
        usuarios.saveAndFlush(profissional);
        cliente = usuario("ana", TipoUsuario.CLIENTE);
        intruso = usuario("bruno", TipoUsuario.CLIENTE);
        servico = criarServico(profissional, "Instalacao de chuveiro", "Troca e instalacao de chuveiro eletrico",
                categoria("eletrica"), "150", "Fortaleza, CE", true);
    }

    private ResultActions pedir() throws Exception {
        return pedir("Preciso trocar o chuveiro do banheiro.");
    }

    private ResultActions pedir(String mensagem) throws Exception {
        return postJson(URL, mapa("servico", servico.getId().toString(), "mensagem", mensagem), cliente);
    }

    private ResultActions acao(Usuario quem, String id, String acao) throws Exception {
        return postJson(URL + id + "/" + acao + "/", mapa(), quem);
    }

    private String novoPedido() throws Exception {
        return campo(pedir().andExpect(status().isCreated()), "id");
    }

    private String pedidoConcluido() throws Exception {
        String id = novoPedido();
        acao(profissional, id, "aceitar").andExpect(status().isOk());
        acao(profissional, id, "concluir").andExpect(status().isOk());
        return id;
    }

    // --- criação -----------------------------------------------------------

    @Test
    void clientePedeServico() throws Exception {
        pedir().andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("pendente"))
                .andExpect(jsonPath("$.status_display").value("Pendente"))
                .andExpect(jsonPath("$.papel").value("cliente"))
                .andExpect(jsonPath("$.acoes[*]", contains("cancelar")))
                .andExpect(jsonPath("$.servico.titulo").value("Instalacao de chuveiro"))
                .andExpect(jsonPath("$.servico.categoria").value("Elétrica"))
                .andExpect(jsonPath("$.servico.preco").value(150.0))
                .andExpect(jsonPath("$.servico.preco_formatado").value("R$ 150,00"))
                .andExpect(jsonPath("$.avaliacao").value(nullValue()))
                .andExpect(jsonPath("$.concluida_em").value(nullValue()))
                .andExpect(jsonPath("$.cliente.nome").value("Ana"))
                // Contato do profissional só é liberado depois do aceite (LGPD)
                .andExpect(jsonPath("$.profissional.telefone").doesNotExist())
                .andExpect(jsonPath("$.profissional.email").doesNotExist());
    }

    @Test
    void pedidoExigeLogin() throws Exception {
        postJson(URL, mapa("servico", servico.getId().toString(), "mensagem", "x".repeat(20)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void naoPodeContratarOProprioServico() throws Exception {
        postJson(URL, mapa("servico", servico.getId().toString(), "mensagem", "Teste de pedido proprio"), profissional)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.servico[0]").value("Voce nao pode contratar o seu proprio servico."));
    }

    @Test
    void mensagemMuitoCurta() throws Exception {
        pedir("oi").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.mensagem[0]")
                        .value("Descreva o que voce precisa (minimo de 10 caracteres)."));
    }

    @Test
    void naoDuplicaPedidoEmAberto() throws Exception {
        pedir().andExpect(status().isCreated());
        pedir().andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.servico[0]").value("Voce ja tem um pedido em aberto para este servico."));
    }

    @Test
    void depoisDeRecusadoOClientePodePedirDeNovo() throws Exception {
        String id = novoPedido();
        acao(profissional, id, "recusar").andExpect(status().isOk());
        pedir().andExpect(status().isCreated());
    }

    @Test
    void profissionalPausadoNaoRecebePedidos() throws Exception {
        profissional.setAceitandoPedidos(false);
        usuarios.saveAndFlush(profissional);
        pedir().andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.servico[0]")
                        .value("Este profissional nao esta aceitando novos pedidos no momento."));
    }

    @Test
    void servicoInativoNaoPodeSerContratado() throws Exception {
        servico.setAtivo(false);
        servicos.saveAndFlush(servico);
        pedir().andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.servico[0]").value("Este servico nao esta disponivel."));
    }

    @Test
    void camposObrigatoriosEServicoInexistente() throws Exception {
        postJson(URL, mapa(), cliente)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.servico[0]").value("Este campo é obrigatório."))
                .andExpect(jsonPath("$.detalhes.mensagem[0]").value("Este campo é obrigatório."));
        String falso = java.util.UUID.randomUUID().toString();
        postJson(URL, mapa("servico", falso, "mensagem", "Preciso de ajuda com isso"), cliente)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.servico[0]").value("Pk inválido \"" + falso + "\" - objeto não existe."));
        postJson(URL, mapa("servico", "nao-e-uuid", "mensagem", "Preciso de ajuda com isso"), cliente)
                .andExpect(status().isBadRequest());
    }

    @Test
    void profissionalTambemPodeContratarOutroProfissional() throws Exception {
        Usuario outroPro = usuario("diego", TipoUsuario.PROFISSIONAL);
        postJson(URL, mapa("servico", servico.getId().toString(), "mensagem", "Preciso trocar o chuveiro"), outroPro)
                .andExpect(status().isCreated());
    }

    // --- fluxo de status ---------------------------------------------------

    @Test
    void fluxoCompletoComAvaliacao() throws Exception {
        String id = novoPedido();

        acao(profissional, id, "aceitar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("aceita"));
        // Depois do aceite, o cliente vê o telefone do profissional (e vice-versa)
        getComo(URL + id + "/", cliente)
                .andExpect(jsonPath("$.profissional.telefone").value("85999990000"))
                .andExpect(jsonPath("$.profissional.email").value("carlos@email.com"));
        getComo(URL + id + "/", profissional)
                .andExpect(jsonPath("$.cliente.email").value("ana@email.com"));

        acao(profissional, id, "concluir")
                .andExpect(jsonPath("$.status").value("concluida"))
                .andExpect(jsonPath("$.concluida_em").value(notNullValue()));

        postJson(URL + id + "/avaliar/", mapa("nota", 5, "comentario", "Otimo"), cliente)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.avaliacao.nota").value(5))
                .andExpect(jsonPath("$.avaliacao.comentario").value("Otimo"))
                .andExpect(jsonPath("$.avaliacao.criado_em").value(endsWith("Z")))
                .andExpect(jsonPath("$.acoes[*]", not(hasItem("avaliar"))));
    }

    @Test
    void acoesDisponiveisDependemDoPapelEDoStatus() throws Exception {
        String id = novoPedido();
        getComo(URL + id + "/", profissional)
                .andExpect(jsonPath("$.papel").value("profissional"))
                .andExpect(jsonPath("$.acoes[*]", contains("aceitar", "recusar")));

        acao(profissional, id, "aceitar");
        getComo(URL + id + "/", profissional).andExpect(jsonPath("$.acoes[*]", contains("concluir")));
        getComo(URL + id + "/", cliente).andExpect(jsonPath("$.acoes[*]", contains("cancelar")));

        acao(profissional, id, "concluir");
        getComo(URL + id + "/", cliente).andExpect(jsonPath("$.acoes[*]", contains("avaliar")));
        getComo(URL + id + "/", profissional).andExpect(jsonPath("$.acoes.length()").value(0));
    }

    @Test
    void soAvaliaDepoisDeConcluir() throws Exception {
        String id = novoPedido();
        postJson(URL + id + "/avaliar/", mapa("nota", 5), cliente)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.status")
                        .value("So e possivel avaliar depois que o servico for concluido."));
        assertThat(jdbc.queryForObject("select count(*) from avaliacoes", Integer.class)).isZero();
    }

    @Test
    void avaliacaoUnica() throws Exception {
        String id = pedidoConcluido();
        postJson(URL + id + "/avaliar/", mapa("nota", 4), cliente).andExpect(status().isCreated());
        postJson(URL + id + "/avaliar/", mapa("nota", 1), cliente)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.avaliacao").value("Esta contratacao ja foi avaliada."));
        assertThat(jdbc.queryForObject("select nota from avaliacoes", Integer.class)).isEqualTo(4);
    }

    @Test
    void notaForaDoIntervalo() throws Exception {
        String id = pedidoConcluido();
        postJson(URL + id + "/avaliar/", mapa("nota", 6), cliente)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.nota[0]").value("Certifique-se de que este valor seja menor ou igual a 5."));
        postJson(URL + id + "/avaliar/", mapa("nota", 0), cliente)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.nota[0]").value("Certifique-se de que este valor seja maior ou igual a 1."));
        postJson(URL + id + "/avaliar/", mapa(), cliente)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.nota[0]").value("Este campo é obrigatório."));
    }

    @Test
    void clienteNaoPodeAceitar() throws Exception {
        String id = novoPedido();
        acao(cliente, id, "aceitar")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").value("Somente o profissional pode aceitar esta contratacao."));
    }

    @Test
    void profissionalNaoPodeAvaliar() throws Exception {
        String id = pedidoConcluido();
        postJson(URL + id + "/avaliar/", mapa("nota", 5), profissional)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").value("Somente o cliente pode avaliar esta contratacao."));
    }

    @Test
    void naoConcluiPedidoPendente() throws Exception {
        String id = novoPedido();
        acao(profissional, id, "concluir")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.status").value("Nao e possivel concluir uma contratacao pendente."));
    }

    @Test
    void depoisDeRecusadaNaoSeAceitaMais() throws Exception {
        String id = novoPedido();
        acao(profissional, id, "recusar").andExpect(status().isOk());
        acao(profissional, id, "aceitar")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.status").value("Nao e possivel aceitar uma contratacao recusada."));
    }

    @Test
    void clienteCancelaPedidoAceito() throws Exception {
        String id = novoPedido();
        acao(profissional, id, "aceitar");
        acao(cliente, id, "cancelar").andExpect(jsonPath("$.status").value("cancelada"));
    }

    @Test
    void clienteCancelaEProfissionalRecusa() throws Exception {
        String id = novoPedido();
        acao(cliente, id, "cancelar").andExpect(jsonPath("$.status").value("cancelada"));

        String outro = novoPedido();
        acao(profissional, outro, "recusar").andExpect(jsonPath("$.status").value("recusada"));
    }

    // --- privacidade e listagem --------------------------------------------

    @Test
    void terceiroNaoVeContratacao() throws Exception {
        String id = novoPedido();
        getComo(URL + id + "/", intruso).andExpect(status().isNotFound());
        getComo(URL, intruso).andExpect(jsonPath("$.count").value(0));
        // Nem agir nela: o 404 vem antes de qualquer outra conferência.
        acao(intruso, id, "aceitar").andExpect(status().isNotFound());
        postJson(URL + id + "/avaliar/", mapa("nota", 5), intruso).andExpect(status().isNotFound());
    }

    @Test
    void listagemExigeLogin() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }

    @Test
    void filtroPorPapel() throws Exception {
        pedir();
        getComo(URL + "?papel=profissional", profissional).andExpect(jsonPath("$.count").value(1));
        getComo(URL + "?papel=cliente", profissional).andExpect(jsonPath("$.count").value(0));
        getComo(URL + "?papel=cliente", cliente).andExpect(jsonPath("$.count").value(1));
        getComo(URL, profissional).andExpect(jsonPath("$.count").value(1));
    }

    @Test
    void filtroPorStatusIgnoraValorInvalido() throws Exception {
        String id = novoPedido();
        acao(profissional, id, "aceitar");
        pedir().andExpect(status().isBadRequest()); // ainda há pedido em aberto (aceito)

        getComo(URL + "?status=aceita", cliente).andExpect(jsonPath("$.count").value(1));
        getComo(URL + "?status=pendente", cliente).andExpect(jsonPath("$.count").value(0));
        getComo(URL + "?status=inventado", cliente).andExpect(jsonPath("$.count").value(1));
    }

    @Test
    void listagemVemDoMaisNovoParaOMaisAntigoEPaginada() throws Exception {
        String primeiro = novoPedido();
        acao(profissional, primeiro, "recusar");
        String segundo = novoPedido();

        getComo(URL, cliente)
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.results[0].id").value(segundo))
                .andExpect(jsonPath("$.results[1].id").value(primeiro))
                .andExpect(jsonPath("$.results[1].status").value("recusada"));
        getComo(URL + "?page_size=1", cliente)
                .andExpect(jsonPath("$.total_pages").value(2))
                .andExpect(jsonPath("$.results.length()").value(1));
    }

    @Test
    void listagemTrazAvaliacaoEAcoes() throws Exception {
        String id = pedidoConcluido();
        postJson(URL + id + "/avaliar/", mapa("nota", 3, "comentario", "Ok"), cliente);
        getComo(URL, cliente)
                .andExpect(jsonPath("$.results[0].avaliacao.nota").value(3))
                .andExpect(jsonPath("$.results[0].acoes.length()").value(0));
    }

    @Test
    void servicoComHistoricoEDesativadoEmVezDeApagado() throws Exception {
        pedir();
        deleteComo("/api/v1/servicos/" + servico.getId() + "/", profissional).andExpect(status().isNoContent());
        recarregar();
        assertThat(servicos.findById(servico.getId()).orElseThrow().isAtivo()).isFalse();
        assertThat(jdbc.queryForObject("select count(*) from contratacoes", Integer.class)).isEqualTo(1);
    }

    @Test
    void limiteDeTrintaPedidosPorHora() throws Exception {
        // Os 30 primeiros passam pelo limite (mesmo os que falham na validação); o 31º é barrado.
        for (int i = 0; i < 30; i++) {
            pedir("curta");
        }
        pedir().andExpect(status().isTooManyRequests());
        // Quem só lê não é afetado por esse limite.
        getComo(URL, cliente).andExpect(status().isOk());
    }

    @Test
    void corpoDoPedidoEJsonObrigatorio() throws Exception {
        Map<String, Object> corpo = mapa("servico", servico.getId().toString());
        mvc.perform(post(URL).with(como(cliente)).contentType("application/json")
                        .content(json.writeValueAsString(corpo)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.mensagem[0]").value("Este campo é obrigatório."));
    }
}
