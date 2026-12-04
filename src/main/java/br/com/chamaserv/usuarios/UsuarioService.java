package br.com.chamaserv.usuarios;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import br.com.chamaserv.core.ArmazenamentoFotos;
import br.com.chamaserv.core.Campos;
import br.com.chamaserv.core.ErroApi;
import br.com.chamaserv.core.Fmt;
import br.com.chamaserv.core.Validador;
import br.com.chamaserv.usuarios.dto.AlterarSenhaRequest;
import br.com.chamaserv.usuarios.dto.RegistroRequest;
import br.com.chamaserv.usuarios.dto.UsuarioResponse;

/** Cadastro, perfil, troca de senha e exclusão de conta. */
@Service
public class UsuarioService {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern USERNAME = Pattern.compile("^[\\w.@+-]+$");
    private static final long TAMANHO_MAXIMO_FOTO = 5L * 1024 * 1024;
    private static final long MAXIMO_PIXELS = 40_000_000L;
    static final String MENSAGEM_IMAGEM_INVALIDA =
            "Faça upload de uma imagem válida. O arquivo enviado não é um arquivo de imagem ou está corrompido.";

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final ArmazenamentoFotos fotos;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder encoder, ArmazenamentoFotos fotos) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.fotos = fotos;
    }

    // ------------------------------------------------------------------ cadastro

    @Transactional
    public Usuario registrar(RegistroRequest r) {
        Validador v = new Validador();

        // Os campos são validados na mesma ordem do serializer do Django.
        String email = validarEmail(v, r.email());
        String username = validarUsername(v, r.username());
        String senha = validarNovaSenha(v, "password", r.password());
        String senha2 = r.password2() == null ? null : r.password2().strip();
        if (r.password2() == null) {
            v.erro("password2", Campos.OBRIGATORIO);
        } else if (senha2.isEmpty()) {
            v.erro("password2", Campos.EM_BRANCO);
        }
        String primeiroNome = r.firstName() == null ? null
                : Campos.texto(v, "first_name", r.firstName(), 150, true);
        if (r.firstName() == null) {
            v.erro("first_name", Campos.OBRIGATORIO);
        }
        String sobrenome = r.lastName() == null ? "" : Campos.texto(v, "last_name", r.lastName(), 150, true);
        TipoUsuario tipo = TipoUsuario.PROFISSIONAL;
        if (r.tipoUsuario() != null) {
            String escolhido = Campos.escolha(v, "tipo_usuario", r.tipoUsuario(), TipoUsuario.valores());
            tipo = escolhido == null ? tipo : TipoUsuario.de(escolhido);
        }
        String telefone = r.telefone() == null ? "" : Campos.texto(v, "telefone", r.telefone(), 20, true);
        String endereco = r.endereco() == null ? "" : Campos.texto(v, "endereco", r.endereco(), 200, true);

        // Só confere as senhas se os campos individuais estiverem corretos (igual ao DRF).
        if (!v.temErros() && !senha.equals(senha2)) {
            v.erro("password2", "As senhas nao conferem.");
        }
        v.lancarSeHouverErros();

        // Sem username informado, o login usa o próprio e-mail.
        if (username == null) {
            username = email;
            if (usuarios.existsByUsernameIgnoreCase(username)) {
                throw ErroApi.validacao(new Validador().erroTexto("email", "Este email ja esta em uso.").erros());
            }
        }

        Usuario usuario = new Usuario();
        usuario.setEmail(email);
        usuario.setUsername(username);
        usuario.setPassword(encoder.encode(senha));
        usuario.setFirstName(primeiroNome);
        usuario.setLastName(sobrenome);
        usuario.setTipoUsuario(tipo);
        usuario.setTelefone(telefone);
        usuario.setEndereco(endereco);
        return usuarios.save(usuario);
    }

    private String validarEmail(Validador v, String bruto) {
        if (bruto == null) {
            v.erro("email", Campos.OBRIGATORIO);
            return null;
        }
        String email = Campos.texto(v, "email", bruto, 254, false);
        if (email == null) {
            return null;
        }
        if (!EMAIL.matcher(email).matches()) {
            v.erro("email", "Insira um endereço de email válido.");
            return null;
        }
        email = email.toLowerCase();
        if (usuarios.existsByEmailIgnoreCase(email)) {
            v.erro("email", "Este email ja esta em uso.");
            return null;
        }
        return email;
    }

    /** Username é opcional; devolve null quando não foi informado. */
    private String validarUsername(Validador v, String bruto) {
        if (bruto == null || bruto.isBlank()) {
            return null;
        }
        String username = Campos.texto(v, "username", bruto, 150, false);
        if (username == null) {
            return null;
        }
        if (!USERNAME.matcher(username).matches()) {
            v.erro("username", "Informe um nome de usuário válido. Este valor pode conter apenas letras, "
                    + "números e os seguintes caracteres @/./+/-/_.");
            return null;
        }
        if (usuarios.existsByUsername(username)) {
            v.erro("username", "Este nome de usuario ja esta em uso.");
            return null;
        }
        return username;
    }

    /** Senha nova: mínimo de 8, nem comum nem só números. Devolve a senha sem espaços nas pontas. */
    private String validarNovaSenha(Validador v, String campo, String bruta) {
        if (bruta == null) {
            v.erro(campo, Campos.OBRIGATORIO);
            return null;
        }
        String senha = bruta.strip();
        if (senha.isEmpty()) {
            v.erro(campo, Campos.EM_BRANCO);
            return null;
        }
        boolean invalida = false;
        for (String erro : ValidadorSenha.validar(senha)) {
            v.erro(campo, erro);
            invalida = true;
        }
        if (senha.length() < ValidadorSenha.TAMANHO_MINIMO) {
            v.erro(campo, Campos.minimoCaracteres(ValidadorSenha.TAMANHO_MINIMO));
            invalida = true;
        }
        return invalida ? null : senha;
    }

    // -------------------------------------------------------------------- perfil

    @Transactional(readOnly = true)
    public UsuarioResponse resposta(Usuario u) {
        return new UsuarioResponse(
                u.getId(), u.getEmail(), u.getUsername(), u.getFirstName(), u.getLastName(),
                u.getTipoUsuario().valor(), u.getTelefone(), u.getBio(), u.getEndereco(),
                urlDaFoto(u), u.getProfissao(), u.getAnosExperiencia(), u.isAceitandoPedidos(),
                Fmt.data(u.getDataNascimento()), Fmt.dataHora(u.getDateJoined()),
                usuarios.contarServicosAtivos(u.getId()));
    }

    /** URL absoluta da foto de perfil, ou null. */
    public String urlDaFoto(Usuario u) {
        return urlDaChave(u.getFotoPerfil());
    }

    /** URL absoluta de uma foto a partir da chave guardada no banco (ex.: "perfis/abc.jpg"), ou null. */
    public String urlDaChave(String chave) {
        return chave == null || chave.isBlank() ? null : fotos.url(chave);
    }

    /**
     * Atualização parcial do perfil (PATCH/PUT). Só os campos enviados mudam.
     * id, email, username e date_joined são somente leitura: se vierem, são ignorados.
     */
    @Transactional
    public UsuarioResponse atualizarPerfil(UUID id, Map<String, Object> campos, MultipartFile foto) {
        Usuario u = usuarios.findById(id).orElseThrow(ErroApi::naoEncontrado);
        Validador v = new Validador();

        if (campos.containsKey("first_name")) {
            String valor = Campos.texto(v, "first_name", campos.get("first_name"), 150, true);
            if (valor != null) {
                u.setFirstName(valor);
            }
        }
        if (campos.containsKey("last_name")) {
            String valor = Campos.texto(v, "last_name", campos.get("last_name"), 150, true);
            if (valor != null) {
                u.setLastName(valor);
            }
        }
        if (campos.containsKey("tipo_usuario")) {
            String valor = Campos.escolha(v, "tipo_usuario", campos.get("tipo_usuario"), TipoUsuario.valores());
            if (valor != null) {
                u.setTipoUsuario(TipoUsuario.de(valor));
            }
        }
        if (campos.containsKey("telefone")) {
            String valor = Campos.texto(v, "telefone", campos.get("telefone"), 20, true);
            if (valor != null) {
                u.setTelefone(valor);
            }
        }
        if (campos.containsKey("bio")) {
            String valor = Campos.texto(v, "bio", campos.get("bio"), 0, true);
            if (valor != null) {
                u.setBio(valor);
            }
        }
        if (campos.containsKey("endereco")) {
            String valor = Campos.texto(v, "endereco", campos.get("endereco"), 200, true);
            if (valor != null) {
                u.setEndereco(valor);
            }
        }

        // Foto: o upload (multipart) ou um valor inválido enviado em JSON.
        String novaChave = null;
        byte[] conteudoFoto = null;
        if (campos.containsKey("foto_perfil")) {
            v.erro("foto_perfil", campos.get("foto_perfil") == null
                    ? Campos.NULO
                    : "O dado submetido não é um arquivo. Certifique-se do tipo de codificação no formulário.");
        } else if (foto != null && !foto.isEmpty()) {
            conteudoFoto = lerFoto(v, foto);
            if (conteudoFoto != null) {
                novaChave = "perfis/" + UUID.randomUUID().toString().replace("-", "") + "."
                        + extensaoDaImagem(conteudoFoto);
            }
        }

        if (campos.containsKey("profissao")) {
            String valor = Campos.texto(v, "profissao", campos.get("profissao"), 100, true);
            if (valor != null) {
                u.setProfissao(valor);
            }
        }
        if (campos.containsKey("anos_experiencia")) {
            Object bruto = campos.get("anos_experiencia");
            if (bruto == null || (bruto instanceof String s && s.isBlank())) {
                u.setAnosExperiencia(null);
            } else {
                Integer valor = Campos.inteiro(v, "anos_experiencia", bruto, 0, 32767);
                if (valor != null) {
                    u.setAnosExperiencia(valor.shortValue());
                }
            }
        }
        if (campos.containsKey("aceitando_pedidos")) {
            Boolean valor = Campos.booleano(v, "aceitando_pedidos", campos.get("aceitando_pedidos"));
            if (valor != null) {
                u.setAceitandoPedidos(valor);
            }
        }
        if (campos.containsKey("data_nascimento")) {
            Object bruto = campos.get("data_nascimento");
            if (bruto == null || (bruto instanceof String s && s.isBlank())) {
                u.setDataNascimento(null);
            } else {
                var valor = Campos.data(v, "data_nascimento", bruto);
                if (valor != null) {
                    u.setDataNascimento(valor);
                }
            }
        }
        v.lancarSeHouverErros();

        String fotoAntiga = u.getFotoPerfil();
        if (novaChave != null) {
            fotos.salvar(novaChave, conteudoFoto, tipoMimeDaImagem(conteudoFoto));
            u.setFotoPerfil(novaChave);
        }
        usuarios.save(u);
        if (novaChave != null && fotoAntiga != null && !fotoAntiga.isBlank()) {
            fotos.apagar(fotoAntiga);
        }
        return resposta(u);
    }

    private byte[] lerFoto(Validador v, MultipartFile foto) {
        if (foto.getSize() > TAMANHO_MAXIMO_FOTO) {
            v.erro("foto_perfil", "A imagem é muito grande. O tamanho máximo é 5 MB.");
            return null;
        }
        byte[] bytes;
        try {
            bytes = foto.getBytes();
        } catch (java.io.IOException e) {
            v.erro("foto_perfil", "Não foi possível ler o arquivo enviado.");
            return null;
        }
        String extensao = extensaoDaImagem(bytes);
        if (extensao == null || !imagemAbre(bytes, extensao)) {
            v.erro("foto_perfil", MENSAGEM_IMAGEM_INVALIDA);
            return null;
        }
        return bytes;
    }

    /**
     * Confere que a imagem abre de verdade, como o Pillow faz no Django: JPEG, PNG e GIF são
     * decodificados (com limite de pixels, contra imagens pequenas no arquivo mas gigantes na
     * memória); do WebP só se confere o cabeçalho, porque o Java não decodifica esse formato.
     */
    static boolean imagemAbre(byte[] bytes, String extensao) {
        if ("webp".equals(extensao)) {
            long declarado = (bytes[4] & 0xFFL) | (bytes[5] & 0xFFL) << 8
                    | (bytes[6] & 0xFFL) << 16 | (bytes[7] & 0xFFL) << 24;
            return declarado >= 4 && declarado + 8 <= bytes.length;
        }
        try (ImageInputStream entrada = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> leitores = ImageIO.getImageReaders(entrada);
            if (!leitores.hasNext()) {
                return false;
            }
            ImageReader leitor = leitores.next();
            try {
                leitor.setInput(entrada);
                long pixels = (long) leitor.getWidth(0) * leitor.getHeight(0);
                if (pixels <= 0 || pixels > MAXIMO_PIXELS) {
                    return false;
                }
                leitor.read(0);
                return true;
            } finally {
                leitor.dispose();
            }
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /** Reconhece JPEG, PNG, GIF e WebP pelos primeiros bytes (não confia no nome nem no tipo enviados). */
    static String extensaoDaImagem(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return "png";
        }
        if (b.length >= 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8'
                && (b[4] == '7' || b[4] == '9') && b[5] == 'a') {
            return "gif";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "webp";
        }
        return null;
    }

    private static String tipoMimeDaImagem(byte[] bytes) {
        return switch (extensaoDaImagem(bytes)) {
            case "jpg" -> "image/jpeg";
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            default -> "image/webp";
        };
    }

    /** Converte os campos de um formulário multipart (sempre texto) no mesmo formato do JSON. */
    public static Map<String, Object> deFormulario(Map<String, String> parametros) {
        return new HashMap<>(parametros);
    }

    // --------------------------------------------------------------------- senha

    @Transactional
    public void alterarSenha(UUID id, AlterarSenhaRequest r) {
        Usuario u = usuarios.findById(id).orElseThrow(ErroApi::naoEncontrado);
        Validador v = new Validador();

        if (r.passwordAtual() == null) {
            v.erro("password_atual", Campos.OBRIGATORIO);
        } else if (r.passwordAtual().isBlank()) {
            v.erro("password_atual", Campos.EM_BRANCO);
        } else if (!encoder.matches(r.passwordAtual().strip(), u.getPassword())) {
            v.erro("password_atual", "Senha atual incorreta.");
        }
        String nova = validarNovaSenha(v, "nova_password", r.novaPassword());
        String nova2 = r.novaPassword2() == null ? null : r.novaPassword2().strip();
        if (r.novaPassword2() == null) {
            v.erro("nova_password2", Campos.OBRIGATORIO);
        } else if (nova2.isEmpty()) {
            v.erro("nova_password2", Campos.EM_BRANCO);
        }
        if (!v.temErros() && !nova.equals(nova2)) {
            v.erro("nova_password2", "As senhas nao conferem.");
        }
        v.lancarSeHouverErros();

        u.setPassword(encoder.encode(nova));
        usuarios.save(u);
    }

    // ------------------------------------------------------------ exclusão (LGPD)

    /**
     * Direito de eliminação (LGPD, art. 18): apaga os dados pessoais e desativa a conta.
     * A linha continua existindo, sem dados pessoais, para que os pedidos e avaliações
     * da outra parte não sejam apagados junto.
     */
    @Transactional
    public void anonimizar(UUID id) {
        Usuario u = usuarios.findById(id).orElseThrow(ErroApi::naoEncontrado);

        String fotoAntiga = u.getFotoPerfil();
        String marcador = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        u.setUsername("removido-" + marcador);
        u.setEmail("removido-" + marcador + "@anonimo.invalid");
        u.setFirstName("Usuario");
        u.setLastName("removido");
        u.setTelefone("");
        u.setBio("");
        u.setEndereco("");
        u.setProfissao("");
        u.setAnosExperiencia(null);
        u.setDataNascimento(null);
        u.setFotoPerfil(null);
        u.setAceitandoPedidos(false);
        u.setAtivo(false);
        // Senha inutilizável: não é um hash válido, então nenhuma senha confere.
        u.setPassword("!" + UUID.randomUUID());
        usuarios.save(u);
        usuarios.desativarServicos(id);

        if (fotoAntiga != null && !fotoAntiga.isBlank()) {
            fotos.apagar(fotoAntiga);
        }
    }
}
