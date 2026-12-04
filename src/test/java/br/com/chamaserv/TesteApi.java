package br.com.chamaserv;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import br.com.chamaserv.core.LimitadorTaxa;
import br.com.chamaserv.servicos.Categoria;
import br.com.chamaserv.servicos.CategoriaRepository;
import br.com.chamaserv.servicos.CategoriaService;
import br.com.chamaserv.servicos.Servico;
import br.com.chamaserv.servicos.ServicoRepository;
import br.com.chamaserv.servicos.TipoPreco;
import br.com.chamaserv.usuarios.JwtService;
import br.com.chamaserv.usuarios.TipoUsuario;
import br.com.chamaserv.usuarios.Usuario;
import br.com.chamaserv.usuarios.UsuarioRepository;
import jakarta.persistence.EntityManager;
import tools.jackson.databind.ObjectMapper;

/**
 * Base dos testes de API: sobe a aplicação inteira com Postgres real (Testcontainers)
 * e chama os endpoints com MockMvc. Cada teste roda numa transação que é desfeita no
 * fim, então os cenários não interferem uns nos outros (as categorias padrão, criadas
 * pela migração V2, continuam lá).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
public abstract class TesteApi {

    protected static final String SENHA = "Senha-Forte-2026";

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper json;
    @Autowired
    protected UsuarioRepository usuarios;
    @Autowired
    protected PasswordEncoder encoder;
    @Autowired
    protected JwtService jwt;
    @Autowired
    protected LimitadorTaxa limitador;
    @Autowired
    protected EntityManager em;

    /** O limite de requisições é por IP: sem zerar, os testes se bloqueariam entre si. */
    @BeforeEach
    void zerarLimites() {
        limitador.limpar();
    }

    /** Envia o corpo como JSON. */
    protected MockHttpServletRequestBuilder comJson(MockHttpServletRequestBuilder requisicao, Object corpo) {
        return requisicao.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corpo));
    }

    protected ResultActions postJson(String url, Object corpo) throws Exception {
        return mvc.perform(comJson(post(url), corpo));
    }

    protected ResultActions postJson(String url, Object corpo, Usuario como) throws Exception {
        return mvc.perform(comJson(post(url), corpo).with(como(como)));
    }

    protected ResultActions patchJson(String url, Object corpo, Usuario como) throws Exception {
        return mvc.perform(comJson(patch(url), corpo).with(como(como)));
    }

    protected ResultActions getComo(String url, Usuario como) throws Exception {
        return mvc.perform(get(url).with(como(como)));
    }

    protected ResultActions deleteComo(String url, Usuario como) throws Exception {
        return mvc.perform(delete(url).with(como(como)));
    }

    /** Faz a requisição como se o usuário estivesse logado (envia um token de acesso válido). */
    protected RequestPostProcessor como(Usuario usuario) {
        return requisicao -> {
            requisicao.addHeader("Authorization", "Bearer " + jwt.novoAcesso(usuario.getId()));
            return requisicao;
        };
    }

    protected Usuario criarUsuario(String username, String email) {
        return criarUsuario(username, email, TipoUsuario.PROFISSIONAL, "");
    }

    protected Usuario criarUsuario(String username, String email, TipoUsuario tipo, String primeiroNome) {
        Usuario u = new Usuario();
        u.setUsername(username);
        u.setEmail(email);
        u.setPassword(encoder.encode(SENHA));
        u.setTipoUsuario(tipo);
        u.setFirstName(primeiroNome);
        return usuarios.saveAndFlush(u);
    }

    @Autowired
    protected ServicoRepository servicos;
    @Autowired
    protected CategoriaRepository categoriasRepo;
    @Autowired
    protected CategoriaService categorias;

    @Autowired
    protected org.springframework.jdbc.core.JdbcTemplate jdbc;

    /** Cria uma contratação direto no banco (status: pendente, aceita, recusada, cancelada ou concluida). */
    protected java.util.UUID criarContratacaoSql(Servico servico, Usuario cliente, String status) {
        java.util.UUID id = java.util.UUID.randomUUID();
        jdbc.update("insert into contratacoes (id, servico_id, cliente_id, profissional_id, mensagem, status) "
                        + "values (?, ?, ?, ?, 'Instalar tomadas', ?)",
                id, servico.getId(), cliente.getId(), servico.getUsuario().getId(), status);
        return id;
    }

    protected void criarAvaliacaoSql(java.util.UUID contratacaoId, int nota, String comentario) {
        jdbc.update("insert into avaliacoes (contratacao_id, nota, comentario) values (?, ?, ?)",
                contratacaoId, nota, comentario);
    }

    /** Uma das 8 categorias padrão pelo slug (ex.: "eletrica"). */
    protected Categoria categoria(String slug) {
        return categoriasRepo.findAll().stream().filter(c -> slug.equals(c.getSlug())).findFirst().orElseThrow();
    }

    /** Cria um serviço direto no banco. Sem preço, o serviço fica "a combinar". */
    protected Servico criarServico(Usuario dono, String titulo, String descricao, Categoria categoria,
            String preco, String localizacao, boolean ativo) {
        Servico s = new Servico();
        s.setUsuario(dono);
        s.setTitulo(titulo);
        s.setDescricao(descricao);
        s.setCategoria(categoria);
        s.setPreco(preco == null ? null : new java.math.BigDecimal(preco));
        s.setTipoPreco(preco == null ? TipoPreco.A_COMBINAR : TipoPreco.FIXO);
        s.setLocalizacao(localizacao);
        s.setAtivo(ativo);
        return servicos.saveAndFlush(s);
    }

    /**
     * Grava o que está pendente e esquece os objetos em memória, para a próxima leitura vir do banco
     * (equivale ao refresh_from_db do Django). Sem o flush antes, o clear() perderia as alterações.
     */
    protected void recarregar() {
        em.flush();
        em.clear();
    }

    protected static Map<String, Object> mapa(Object... paresChaveValor) {
        Map<String, Object> mapa = new java.util.LinkedHashMap<>();
        for (int i = 0; i < paresChaveValor.length; i += 2) {
            mapa.put((String) paresChaveValor[i], paresChaveValor[i + 1]);
        }
        return mapa;
    }

    /** Lê um campo do JSON da resposta (ex.: "access"). */
    protected String campo(ResultActions resultado, String nome) throws Exception {
        return json.readTree(resultado.andReturn().getResponse().getContentAsString()).get(nome).asString();
    }
}
