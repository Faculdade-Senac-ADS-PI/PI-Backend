package br.com.chamaserv.servicos;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.chamaserv.core.ErroApi;
import br.com.chamaserv.core.Fmt;
import br.com.chamaserv.core.Pagina;
import br.com.chamaserv.core.Paginador;
import br.com.chamaserv.servicos.ConsultaProfissionais.AvaliacaoLinha;
import br.com.chamaserv.servicos.ConsultaProfissionais.Filtro;
import br.com.chamaserv.servicos.ConsultaProfissionais.Linha;
import br.com.chamaserv.servicos.dto.EstatisticasResponse;
import br.com.chamaserv.servicos.dto.ProfissionalDetalheResponse;
import br.com.chamaserv.servicos.dto.ProfissionalDetalheResponse.AvaliacaoPublica;
import br.com.chamaserv.servicos.dto.ProfissionalDetalheResponse.ServicoResumo;
import br.com.chamaserv.servicos.dto.ProfissionalResponse;
import br.com.chamaserv.servicos.dto.ProfissionalResponse.CategoriaResumo;
import br.com.chamaserv.usuarios.Usuario;
import br.com.chamaserv.usuarios.UsuarioRepository;
import br.com.chamaserv.usuarios.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;

/** Catálogo público: profissionais (pessoas ou empresas) com os seus serviços e avaliações. */
@Service
public class ProfissionalService {

    private static final int AVALIACOES_NO_PERFIL = 20;

    private final ConsultaProfissionais consulta;
    private final UsuarioRepository usuarios;
    private final ServicoRepository servicos;
    private final UsuarioService usuarioService;

    public ProfissionalService(ConsultaProfissionais consulta, UsuarioRepository usuarios,
            ServicoRepository servicos, UsuarioService usuarioService) {
        this.consulta = consulta;
        this.usuarios = usuarios;
        this.servicos = servicos;
        this.usuarioService = usuarioService;
    }

    /** Busca com ?categoria=<slug> &cidade= &search= &nota_min= &ordering=relevancia|nota|preco|-preco|recentes. */
    @Transactional(readOnly = true)
    public Pagina<ProfissionalResponse> listar(HttpServletRequest req) {
        Filtro filtro = new Filtro(
                naoVazio(req.getParameter("categoria")),
                naoVazio(estripado(req.getParameter("cidade"))),
                naoVazio(estripado(req.getParameter("search"))),
                notaMinima(req.getParameter("nota_min")),
                req.getParameter("ordering"));

        Pagina<Linha> pagina = Paginador.paginar(req, Sort.unsorted(), p -> consulta.buscar(filtro, p), l -> l);
        return new Pagina<>(pagina.count(), pagina.totalPages(), pagina.currentPage(), pagina.next(),
                pagina.previous(), montarCards(pagina.results()));
    }

    @Transactional(readOnly = true)
    public ProfissionalDetalheResponse detalhar(UUID id) {
        Linha linha = consulta.buscarPorId(id).orElseThrow(ErroApi::naoEncontrado);
        Map<UUID, List<Servico>> ativos = servicosAtivosPorUsuario(List.of(id));
        Usuario usuario = usuarios.findById(id).orElseThrow(ErroApi::naoEncontrado);
        List<Servico> doProfissional = ativos.getOrDefault(id, List.of());

        ProfissionalResponse card = card(usuario, linha, doProfissional);
        List<ServicoResumo> listaDeServicos = doProfissional.stream().map(ProfissionalService::resumo).toList();
        List<AvaliacaoPublica> avaliacoes = consulta.ultimasAvaliacoes(id, AVALIACOES_NO_PERFIL).stream()
                .map(this::avaliacaoPublica).toList();

        // Chaves "5" a "1", sempre presentes (nota sem avaliações vale 0).
        Map<Integer, Long> contagem = consulta.distribuicaoDeNotas(id);
        Map<String, Long> distribuicao = new LinkedHashMap<>();
        for (int nota = 5; nota >= 1; nota--) {
            distribuicao.put(String.valueOf(nota), contagem.getOrDefault(nota, 0L));
        }
        return ProfissionalDetalheResponse.de(card, listaDeServicos, avaliacoes, distribuicao);
    }

    @Transactional(readOnly = true)
    public EstatisticasResponse estatisticas() {
        ConsultaProfissionais.ResumoAvaliacoes resumo = consulta.resumoDasAvaliacoes();
        return new EstatisticasResponse(
                consulta.contarProfissionais(),
                consulta.contarServicosAtivos(),
                consulta.contarContratacoesConcluidas(),
                resumo.total(),
                arredondar(resumo.media()));
    }

    // ------------------------------------------------------------------ cards

    /** Carrega usuários e serviços de todos os cards de uma vez (sem uma consulta por profissional). */
    private List<ProfissionalResponse> montarCards(List<Linha> linhas) {
        List<UUID> ids = linhas.stream().map(Linha::id).toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<UUID, Usuario> porId = usuarios.findAllById(ids).stream()
                .collect(Collectors.toMap(Usuario::getId, u -> u));
        Map<UUID, List<Servico>> ativos = servicosAtivosPorUsuario(ids);
        return linhas.stream()
                .map(l -> card(porId.get(l.id()), l, ativos.getOrDefault(l.id(), List.of())))
                .toList();
    }

    private Map<UUID, List<Servico>> servicosAtivosPorUsuario(List<UUID> ids) {
        return servicos.buscarAtivosDosUsuarios(ids).stream()
                .collect(Collectors.groupingBy(s -> s.getUsuario().getId(), LinkedHashMap::new, Collectors.toList()));
    }

    private ProfissionalResponse card(Usuario u, Linha linha, List<Servico> ativos) {
        return new ProfissionalResponse(
                u.getId(),
                nome(u),
                usuarioService.urlDaFoto(u),
                u.getTipoUsuario().valor(),
                profissao(u, ativos),
                u.getBio(),
                cidade(u, ativos),
                u.getAnosExperiencia(),
                u.isAceitandoPedidos(),
                categorias(ativos),
                Fmt.decimal(linha.precoMinimo()),
                arredondar(linha.notaMedia()),
                linha.totalAvaliacoes(),
                linha.totalConcluidos(),
                ativos.size(),
                Fmt.dataHora(u.getDateJoined()));
    }

    private static String nome(Usuario u) {
        String completo = u.nomeCompleto();
        if (!completo.isEmpty()) {
            return completo;
        }
        return u.getFirstName().isEmpty() ? "Profissional" : u.getFirstName();
    }

    /** A profissão do perfil; sem ela, o título do serviço mais antigo. */
    private static String profissao(Usuario u, List<Servico> ativos) {
        if (!u.getProfissao().isEmpty()) {
            return u.getProfissao();
        }
        return ativos.isEmpty() ? "" : ativos.getFirst().getTitulo();
    }

    /** O endereço do perfil; sem ele, a primeira localização preenchida entre os serviços. */
    private static String cidade(Usuario u, List<Servico> ativos) {
        if (!u.getEndereco().isEmpty()) {
            return u.getEndereco();
        }
        return ativos.stream().map(Servico::getLocalizacao).filter(l -> !l.isEmpty()).findFirst().orElse("");
    }

    /** Categorias dos serviços sem repetir, na ordem em que os serviços foram criados. */
    private static List<CategoriaResumo> categorias(List<Servico> ativos) {
        Set<Long> vistas = new LinkedHashSet<>();
        List<CategoriaResumo> lista = new ArrayList<>();
        for (Servico s : ativos) {
            Categoria c = s.getCategoria();
            if (vistas.add(c.getId())) {
                lista.add(new CategoriaResumo(c.getSlug(), c.getNome(), c.getIcone()));
            }
        }
        return lista;
    }

    private static ServicoResumo resumo(Servico s) {
        return new ServicoResumo(s.getId(), s.getTitulo(), s.getDescricao(),
                new ServicoResumo.Categoria(s.getCategoria().getSlug(), s.getCategoria().getNome()),
                Fmt.decimal(s.getPreco()), Fmt.preco(s.getPreco()), s.getTipoPreco().valor(), s.getLocalizacao());
    }

    private AvaliacaoPublica avaliacaoPublica(AvaliacaoLinha a) {
        String primeiroNome = a.clienteNome() == null || a.clienteNome().isEmpty() ? "Cliente" : a.clienteNome();
        return new AvaliacaoPublica(a.id(), a.nota(), a.comentario(), Fmt.dataHora(a.criadoEm()),
                new AvaliacaoPublica.Cliente(primeiroNome, usuarioService.urlDaChave(a.clienteFoto())),
                a.servicoTitulo());
    }

    // --------------------------------------------------------------- utilidades

    /**
     * Arredonda a nota para 1 casa (metade para o par, sobre o valor binário, como na versão anterior da API).
     * Devolve null quando não há nota.
     */
    static Double arredondar(Double nota) {
        return nota == null ? null : new BigDecimal(nota).setScale(1, RoundingMode.HALF_EVEN).doubleValue();
    }

    private static String estripado(String valor) {
        return valor == null ? null : valor.strip();
    }

    private static String naoVazio(String valor) {
        return valor == null || valor.isEmpty() ? null : valor;
    }

    /** nota_min inválida vale como "sem filtro" (0), em vez de dar erro. */
    private static double notaMinima(String valor) {
        if (valor == null || valor.isBlank()) {
            return 0;
        }
        try {
            return Double.parseDouble(valor.strip());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
