package br.com.chamaserv.servicos;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.chamaserv.core.Campos;
import br.com.chamaserv.core.ErroApi;
import br.com.chamaserv.core.Fmt;
import br.com.chamaserv.core.Pagina;
import br.com.chamaserv.core.Paginador;
import br.com.chamaserv.core.Validador;
import br.com.chamaserv.servicos.dto.ServicoDetalheResponse;
import br.com.chamaserv.servicos.dto.ServicoListResponse;
import br.com.chamaserv.usuarios.Usuario;
import br.com.chamaserv.usuarios.UsuarioRepository;
import br.com.chamaserv.usuarios.UsuarioService;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;

/** Publicar, listar, editar e remover serviços. */
@Service
public class ServicoService {

    private static final String SEM_PERMISSAO = "Você não tem permissão para executar essa ação.";

    /** Campos pelos quais a listagem pode ser ordenada (nome na API → nome na entidade). */
    private static final Map<String, String> CAMPOS_ORDENAVEIS =
            Map.of("preco", "preco", "criado_em", "criadoEm", "titulo", "titulo");

    private final ServicoRepository servicos;
    private final CategoriaRepository categorias;
    private final UsuarioRepository usuarios;
    private final UsuarioService usuarioService;

    public ServicoService(ServicoRepository servicos, CategoriaRepository categorias,
            UsuarioRepository usuarios, UsuarioService usuarioService) {
        this.servicos = servicos;
        this.categorias = categorias;
        this.usuarios = usuarios;
        this.usuarioService = usuarioService;
    }

    // ------------------------------------------------------------------ leitura

    /**
     * Lista os serviços ativos de contas ativas, com filtros, busca e ordenação.
     * Com ?meus=true devolve todos os serviços do usuário logado (inclusive inativos),
     * ignorando filtros e ordenação, como o Django.
     */
    @Transactional(readOnly = true)
    public Pagina<ServicoListResponse> listar(Usuario atual, HttpServletRequest requisicao) {
        String meus = requisicao.getParameter("meus");
        if (meus != null && meus.equalsIgnoreCase("true")) {
            if (atual == null) {
                throw ErroApi.naoAutenticado("Entre na sua conta para ver os seus servicos.");
            }
            Specification<Servico> doUsuario = (r, q, cb) -> cb.equal(r.get("usuario").get("id"), atual.getId());
            return Paginador.paginar(requisicao, Sort.by(Sort.Order.desc("criadoEm"), Sort.Order.asc("id")),
                    pagina -> servicos.findAll(doUsuario, pagina), this::paraLista);
        }

        Specification<Servico> filtro = ativoDeContaAtiva().and(filtros(requisicao));
        return Paginador.paginar(requisicao, ordenacao(requisicao.getParameter("ordering")),
                pagina -> servicos.findAll(filtro, pagina), this::paraLista);
    }

    /** Detalhe. O dono enxerga também os próprios serviços inativos; os demais, só os ativos. */
    @Transactional(readOnly = true)
    public ServicoDetalheResponse detalhar(Usuario atual, UUID id) {
        return paraDetalhe(buscarVisivel(atual, id));
    }

    private static Specification<Servico> ativoDeContaAtiva() {
        return (r, q, cb) -> cb.and(cb.isTrue(r.get("ativo")), cb.isTrue(r.get("usuario").get("ativo")));
    }

    private Servico buscarVisivel(Usuario atual, UUID id) {
        Servico s = servicos.buscarCompleto(id).orElseThrow(ErroApi::naoEncontrado);
        boolean visivel = atual != null
                ? s.isAtivo() || s.getUsuario().getId().equals(atual.getId())
                : s.isAtivo() && s.getUsuario().isAtivo();
        if (!visivel) {
            throw ErroApi.naoEncontrado();
        }
        return s;
    }

    // ----------------------------------------------------------- filtros e busca

    /** Filtros do ServicoFilter do Django: categoria, tipo_preco, localizacao, preco_min, preco_max, autor + search. */
    private Specification<Servico> filtros(HttpServletRequest req) {
        Validador v = new Validador();
        List<Specification<Servico>> partes = new ArrayList<>();

        String categoria = valor(req, "categoria");
        if (categoria != null) {
            try {
                Long id = Long.valueOf(categoria);
                partes.add((r, q, cb) -> cb.equal(r.get("categoria").get("id"), id));
            } catch (NumberFormatException e) {
                v.erro("categoria", "Informe um número.");
            }
        }
        String tipo = valor(req, "tipo_preco");
        if (tipo != null) {
            TipoPreco escolhido = TipoPreco.de(tipo);
            if (escolhido == null) {
                v.erro("tipo_preco", "Faça uma escolha válida. " + tipo + " não é uma das escolhas disponíveis.");
            } else {
                partes.add((r, q, cb) -> cb.equal(r.get("tipoPreco"), escolhido));
            }
        }
        String localizacao = valor(req, "localizacao");
        if (localizacao != null) {
            partes.add((r, q, cb) -> contem(cb, r.get("localizacao"), localizacao));
        }
        BigDecimal minimo = numero(v, req, "preco_min");
        if (minimo != null) {
            partes.add((r, q, cb) -> cb.greaterThanOrEqualTo(r.<BigDecimal>get("preco"), minimo));
        }
        BigDecimal maximo = numero(v, req, "preco_max");
        if (maximo != null) {
            partes.add((r, q, cb) -> cb.lessThanOrEqualTo(r.<BigDecimal>get("preco"), maximo));
        }
        String autor = valor(req, "autor");
        if (autor != null) {
            try {
                UUID id = UUID.fromString(autor);
                partes.add((r, q, cb) -> cb.equal(r.get("usuario").get("id"), id));
            } catch (IllegalArgumentException e) {
                v.erro("autor", "Informe um UUID válido.");
            }
        }
        v.lancarSeHouverErros();

        // Busca: cada palavra precisa aparecer no título OU na descrição (palavras separadas por espaço ou vírgula).
        String busca = req.getParameter("search");
        if (busca != null) {
            for (String termo : busca.replace(',', ' ').split("\\s+")) {
                if (!termo.isBlank()) {
                    partes.add((r, q, cb) -> cb.or(contem(cb, r.get("titulo"), termo),
                            contem(cb, r.get("descricao"), termo)));
                }
            }
        }
        return partes.stream().reduce(Specification.unrestricted(), Specification::and);
    }

    private static String valor(HttpServletRequest req, String nome) {
        String v = req.getParameter(nome);
        return v == null || v.isBlank() ? null : v.strip();
    }

    private static BigDecimal numero(Validador v, HttpServletRequest req, String nome) {
        String texto = valor(req, nome);
        if (texto == null) {
            return null;
        }
        try {
            return new BigDecimal(texto);
        } catch (NumberFormatException e) {
            v.erro(nome, "Informe um número.");
            return null;
        }
    }

    /** "contém, sem diferenciar maiúsculas" (icontains), tratando % e _ como texto comum. */
    private static Predicate contem(CriteriaBuilder cb, Expression<String> campo, String termo) {
        String escapado = termo.toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return cb.like(cb.lower(campo), "%" + escapado + "%", '\\');
    }

    /** ?ordering=preco,-titulo. Campos desconhecidos são ignorados; o padrão é o mais recente primeiro. */
    private static Sort ordenacao(String pedido) {
        List<Sort.Order> ordens = new ArrayList<>();
        Set<String> usados = new LinkedHashSet<>();
        if (pedido != null) {
            for (String item : pedido.split(",")) {
                String termo = item.strip();
                boolean decrescente = termo.startsWith("-");
                String campo = CAMPOS_ORDENAVEIS.get(decrescente ? termo.substring(1) : termo);
                if (campo != null && usados.add(campo)) {
                    ordens.add(decrescente ? Sort.Order.desc(campo) : Sort.Order.asc(campo));
                }
            }
        }
        if (ordens.isEmpty()) {
            ordens.add(Sort.Order.desc("criadoEm"));
        }
        ordens.add(Sort.Order.asc("id")); // desempate, para a paginação não embaralhar
        return Sort.by(ordens);
    }

    // ------------------------------------------------------------------ escrita

    @Transactional
    public ServicoDetalheResponse criar(Usuario atual, Map<String, Object> corpo) {
        Dados dados = validar(corpo, null, true);
        if (!atual.ehPrestador()) {
            throw ErroApi.proibido("Apenas profissionais e empresas podem publicar servicos.");
        }
        Servico s = new Servico();
        s.setUsuario(usuarios.getReferenceById(atual.getId()));
        aplicar(s, dados);
        servicos.saveAndFlush(s);
        return paraDetalhe(servicos.buscarCompleto(s.getId()).orElseThrow());
    }

    /** PATCH atualiza só o que veio; PUT (completo=true) exige titulo, descricao e categoria. */
    @Transactional
    public ServicoDetalheResponse atualizar(Usuario atual, UUID id, Map<String, Object> corpo, boolean completo) {
        Servico s = buscarDoDono(atual, id);
        Dados dados = validar(corpo, s, completo);
        aplicar(s, dados);
        servicos.saveAndFlush(s);
        return paraDetalhe(s);
    }

    /** Se o serviço já tem contratações só é desativado, para preservar o histórico e as avaliações. */
    @Transactional
    public void excluir(Usuario atual, UUID id) {
        Servico s = buscarDoDono(atual, id);
        if (servicos.temContratacoes(s.getId())) {
            s.setAtivo(false);
            servicos.saveAndFlush(s);
        } else {
            servicos.delete(s);
        }
    }

    /** 404 se não existe (ou não é visível para o usuário); 403 se existe mas é de outra pessoa. */
    private Servico buscarDoDono(Usuario atual, UUID id) {
        Servico s = buscarVisivel(atual, id);
        if (!s.getUsuario().getId().equals(atual.getId())) {
            throw ErroApi.proibido(SEM_PERMISSAO);
        }
        return s;
    }

    /** Valores já validados, prontos para aplicar. Um campo null significa "não veio". */
    private static final class Dados {
        String titulo;
        String descricao;
        Categoria categoria;
        boolean precoInformado;
        BigDecimal preco;
        TipoPreco tipoPreco;
        String localizacao;
        Boolean ativo;
    }

    private Dados validar(Map<String, Object> corpo, Servico atual, boolean completo) {
        Validador v = new Validador();
        Dados d = new Dados();

        if (corpo.containsKey("titulo")) {
            d.titulo = Campos.texto(v, "titulo", corpo.get("titulo"), 200, false);
        } else if (completo) {
            v.erro("titulo", Campos.OBRIGATORIO);
        }
        if (corpo.containsKey("descricao")) {
            d.descricao = Campos.texto(v, "descricao", corpo.get("descricao"), 0, false);
        } else if (completo) {
            v.erro("descricao", Campos.OBRIGATORIO);
        }
        if (corpo.containsKey("categoria")) {
            d.categoria = lerCategoria(v, corpo.get("categoria"));
        } else if (completo) {
            v.erro("categoria", Campos.OBRIGATORIO);
        }
        if (corpo.containsKey("preco")) {
            d.precoInformado = true;
            Object bruto = corpo.get("preco");
            if (bruto != null) {
                d.preco = Campos.decimal(v, "preco", bruto, 10, 2);
                if (d.preco != null && d.preco.signum() < 0) {
                    v.erro("preco", "Certifique-se de que este valor seja maior ou igual a 0.");
                    d.preco = null;
                }
            }
        }
        if (corpo.containsKey("tipo_preco")) {
            String escolhido = Campos.escolha(v, "tipo_preco", corpo.get("tipo_preco"), TipoPreco.valores());
            d.tipoPreco = escolhido == null ? null : TipoPreco.de(escolhido);
        }
        if (corpo.containsKey("localizacao")) {
            d.localizacao = Campos.texto(v, "localizacao", corpo.get("localizacao"), 200, true);
        }
        if (corpo.containsKey("ativo")) {
            d.ativo = Campos.booleano(v, "ativo", corpo.get("ativo"));
        }

        // Regra entre os campos: preço fixo exige preço; "a combinar" não pode ter preço.
        // (O Django ignorava os valores já salvos num PATCH parcial e falhava sem motivo; aqui
        // os campos que não vieram usam o valor atual do serviço.)
        if (!v.temErros()) {
            TipoPreco tipo = d.tipoPreco != null ? d.tipoPreco
                    : atual != null ? atual.getTipoPreco() : TipoPreco.FIXO;
            BigDecimal preco = d.precoInformado ? d.preco : atual != null ? atual.getPreco() : null;
            if (tipo == TipoPreco.FIXO && preco == null) {
                v.erro("preco", "Preco e obrigatorio quando o tipo e 'fixo'.");
            } else if (tipo == TipoPreco.A_COMBINAR && preco != null) {
                v.erro("preco", "Preco deve ser vazio quando o tipo e 'a combinar'.");
            }
        }
        v.lancarSeHouverErros();
        return d;
    }

    private Categoria lerCategoria(Validador v, Object bruto) {
        Long id = null;
        if (bruto instanceof Integer i) {
            id = i.longValue();
        } else if (bruto instanceof Long l) {
            id = l;
        } else if (bruto instanceof String s) {
            try {
                id = Long.valueOf(s.strip());
            } catch (NumberFormatException e) {
                id = null;
            }
        }
        if (id == null) {
            String tipo = bruto == null ? "NoneType" : bruto instanceof String ? "str" : bruto.getClass().getSimpleName();
            v.erro("categoria", bruto == null ? Campos.NULO
                    : "Tipo incorreto. Esperado valor pk, recebeu " + tipo + ".");
            return null;
        }
        Long procurado = id;
        Categoria categoria = categorias.findById(procurado).orElse(null);
        if (categoria == null) {
            v.erro("categoria", "Pk inválido \"" + procurado + "\" - objeto não existe.");
        }
        return categoria;
    }

    private static void aplicar(Servico s, Dados d) {
        if (d.titulo != null) {
            s.setTitulo(d.titulo);
        }
        if (d.descricao != null) {
            s.setDescricao(d.descricao);
        }
        if (d.categoria != null) {
            s.setCategoria(d.categoria);
        }
        if (d.tipoPreco != null) {
            s.setTipoPreco(d.tipoPreco);
        }
        if (d.precoInformado) {
            s.setPreco(d.preco);
        }
        if (d.localizacao != null) {
            s.setLocalizacao(d.localizacao);
        }
        if (d.ativo != null) {
            s.setAtivo(d.ativo);
        }
    }

    // ---------------------------------------------------------------- respostas

    private ServicoListResponse paraLista(Servico s) {
        Usuario u = s.getUsuario();
        return new ServicoListResponse(
                s.getId(), s.getTitulo(), s.getDescricao(), s.getCategoria().getNome(),
                Fmt.decimal(s.getPreco()), Fmt.preco(s.getPreco()), s.getTipoPreco().valor(),
                s.getLocalizacao(), s.isAtivo(), Fmt.dataHora(s.getCriadoEm()),
                new ServicoListResponse.Autor(u.getId(), nomeDeExibicao(u), u.getTipoUsuario().valor(),
                        usuarioService.urlDaFoto(u)));
    }

    private ServicoDetalheResponse paraDetalhe(Servico s) {
        Usuario u = s.getUsuario();
        return new ServicoDetalheResponse(
                s.getId(), s.getTitulo(), s.getDescricao(), s.getCategoria().getId(), s.getCategoria().getNome(),
                Fmt.decimal(s.getPreco()), Fmt.preco(s.getPreco()), s.getTipoPreco().valor(),
                s.getLocalizacao(), s.isAtivo(), Fmt.dataHora(s.getCriadoEm()), Fmt.dataHora(s.getAtualizadoEm()),
                new ServicoDetalheResponse.Autor(u.getId(), nomeDeExibicao(u), u.getTipoUsuario().valor(),
                        u.getProfissao(), u.getBio(), u.getTelefone(), usuarioService.urlDaFoto(u),
                        usuarios.contarServicosAtivos(u.getId())));
    }

    /** Nome completo, ou o username quando a pessoa não informou o nome. */
    private static String nomeDeExibicao(Usuario u) {
        String nome = u.nomeCompleto();
        return nome.isEmpty() ? u.getUsername() : nome;
    }
}
