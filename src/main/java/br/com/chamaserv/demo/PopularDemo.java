package br.com.chamaserv.demo;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.chamaserv.servicos.Categoria;
import br.com.chamaserv.servicos.CategoriaRepository;
import br.com.chamaserv.servicos.Servico;
import br.com.chamaserv.servicos.ServicoRepository;
import br.com.chamaserv.servicos.TipoPreco;
import br.com.chamaserv.usuarios.TipoUsuario;
import br.com.chamaserv.usuarios.Usuario;
import br.com.chamaserv.usuarios.UsuarioRepository;

/**
 * Cria perfis de DEMONSTRAÇÃO para testar o site localmente ou na apresentação
 * (equivale ao "manage.py popular_demo" do Django).
 *
 * Como usar (com o banco do docker compose ligado):
 *   ./mvnw spring-boot:run -Dspring-boot.run.arguments=--popular-demo     cria os perfis
 *   ./mvnw spring-boot:run -Dspring-boot.run.arguments=--remover-demo     apaga tudo o que foi criado
 *
 * Os perfis são fictícios e identificados como "(demonstração)". As contas não têm senha
 * utilizável (ninguém consegue entrar com elas). Não rode em produção com o site aberto ao público.
 */
@Component
public class PopularDemo implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PopularDemo.class);
    static final String DOMINIO = "demo.chamaserv.local";

    private record Item(String titulo, Integer preco) {
    }

    private record Perfil(String nome, String sobrenome, String profissao, String cidade, int anos,
            String categoria, List<Item> servicos) {
    }

    private static final List<Perfil> PERFIS = List.of(
            new Perfil("Carlos", "Pereira", "Eletricista", "Fortaleza, CE", 12, "eletrica",
                    List.of(new Item("Instalação de tomadas e interruptores", 80),
                            new Item("Revisão de quadro de energia", 220))),
            new Perfil("Mariana", "Souza", "Pintora residencial", "Fortaleza, CE", 8, "pintura",
                    List.of(new Item("Pintura interna de apartamento", 900), new Item("Textura e grafiato", 450))),
            new Perfil("João", "Almeida", "Encanador", "Caucaia, CE", 15, "hidraulica",
                    List.of(new Item("Conserto de vazamentos", 120), new Item("Instalação de chuveiro", 90))),
            new Perfil("Fernanda", "Lima", "Técnica em informática", "Maracanaú, CE", 5, "informatica",
                    List.of(new Item("Formatação e limpeza de computador", 100))),
            new Perfil("Paulo", "Dias", "Pedreiro", "Fortaleza, CE", 18, "reformas",
                    List.of(new Item("Assentamento de piso e revestimento", 60), new Item("Pequenas reformas", null))),
            new Perfil("Laura", "Fernandes", "Diarista", "Eusébio, CE", 4, "limpeza",
                    List.of(new Item("Limpeza residencial completa", 150), new Item("Limpeza pós-obra", 280))));

    private final UsuarioRepository usuarios;
    private final ServicoRepository servicos;
    private final CategoriaRepository categorias;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transacao;

    public PopularDemo(UsuarioRepository usuarios, ServicoRepository servicos, CategoriaRepository categorias,
            JdbcTemplate jdbc, TransactionTemplate transacao) {
        this.usuarios = usuarios;
        this.servicos = servicos;
        this.categorias = categorias;
        this.jdbc = jdbc;
        this.transacao = transacao;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (args.containsOption("popular-demo")) {
            log.info("{} perfis de demonstração criados.", popular());
        }
        if (args.containsOption("remover-demo")) {
            log.info("Removidos {} registros de demonstração.", remover());
        }
    }

    /** Cria os perfis que ainda não existem. Devolve quantos foram criados (pode rodar várias vezes). */
    public int popular() {
        Integer criados = transacao.execute(status -> {
            int total = 0;
            for (Perfil p : PERFIS) {
                String email = email(p);
                if (!usuarios.buscarPorIdentificador(email).isEmpty()) {
                    continue;
                }
                Usuario u = new Usuario();
                u.setEmail(email);
                u.setUsername(email);
                u.setFirstName(p.nome());
                u.setLastName(p.sobrenome());
                u.setTipoUsuario(TipoUsuario.PROFISSIONAL);
                u.setProfissao(p.profissao() + " (demonstração)");
                u.setEndereco(p.cidade());
                u.setAnosExperiencia((short) p.anos());
                u.setBio("Perfil fictício criado para demonstração da plataforma ChamaServ.");
                u.setPassword("!" + UUID.randomUUID()); // senha inutilizável
                usuarios.save(u);

                Categoria categoria = categorias.findBySlug(p.categoria()).orElseThrow();
                for (Item item : p.servicos()) {
                    Servico s = new Servico();
                    s.setUsuario(u);
                    s.setTitulo(item.titulo());
                    s.setDescricao(item.titulo() + " em " + p.cidade() + ". Serviço de demonstração.");
                    s.setCategoria(categoria);
                    s.setPreco(item.preco() == null ? null : BigDecimal.valueOf(item.preco()));
                    s.setTipoPreco(item.preco() == null ? TipoPreco.A_COMBINAR : TipoPreco.FIXO);
                    s.setLocalizacao(p.cidade());
                    servicos.save(s);
                }
                total++;
            }
            // Grava tudo agora: as consultas do catálogo leem por JDBC e não enxergam o que está pendente.
            servicos.flush();
            return total;
        });
        return criados == null ? 0 : criados;
    }

    /** Apaga os perfis de demonstração e os serviços deles. Devolve quantos registros foram removidos. */
    public int remover() {
        Integer removidos = transacao.execute(status -> {
            servicos.flush(); // o delete abaixo é SQL direto: precisa enxergar o que o Hibernate ainda não gravou
            String padrao = "%@" + DOMINIO;
            int total = jdbc.update(
                    "delete from servicos where usuario_id in (select id from usuarios where email like ?)", padrao);
            return total + jdbc.update("delete from usuarios where email like ?", padrao);
        });
        return removidos == null ? 0 : removidos;
    }

    /** Ex.: "joao.almeida@demo.chamaserv.local" (sem acento nem cedilha). */
    private static String email(Perfil p) {
        String nome = p.nome().toLowerCase().replace("ã", "a").replace("ç", "c");
        return nome + "." + p.sobrenome().toLowerCase() + "@" + DOMINIO;
    }
}
