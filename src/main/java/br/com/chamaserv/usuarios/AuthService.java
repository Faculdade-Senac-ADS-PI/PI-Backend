package br.com.chamaserv.usuarios;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.chamaserv.core.Campos;
import br.com.chamaserv.core.ErroApi;
import br.com.chamaserv.core.Validador;
import br.com.chamaserv.usuarios.dto.LoginRequest;
import br.com.chamaserv.usuarios.dto.TokensResponse;

/** Login, renovação e verificação de tokens. */
@Service
public class AuthService {

    static final String CREDENCIAIS_INVALIDAS = "E-mail ou senha incorretos.";
    private final UsuarioRepository usuarios;
    private final TokenRevogadoRepository revogados;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    /** Hash de mentira, usado para gastar o mesmo tempo quando o e-mail não existe. */
    private final String hashFalso;

    public AuthService(UsuarioRepository usuarios, TokenRevogadoRepository revogados,
            PasswordEncoder encoder, JwtService jwt) {
        this.usuarios = usuarios;
        this.revogados = revogados;
        this.encoder = encoder;
        this.jwt = jwt;
        this.hashFalso = encoder.encode("senha-falsa-para-igualar-o-tempo");
    }

    /**
     * Confere e-mail (ou username) e senha, sem diferenciar maiúsculas no identificador.
     * Devolve o usuário, ou null se as credenciais não valem. Quando o usuário não existe
     * o hash é calculado do mesmo jeito, para o tempo de resposta não revelar se o e-mail existe.
     */
    public Usuario autenticar(String identificador, String senha) {
        List<Usuario> candidatos = usuarios.buscarPorIdentificador(identificador);
        if (candidatos.isEmpty()) {
            encoder.matches(senha, hashFalso);
            return null;
        }
        Usuario usuario = candidatos.getFirst();
        boolean senhaCorreta = encoder.matches(senha, usuario.getPassword());
        return senhaCorreta && usuario.isAtivo() ? usuario : null;
    }

    public TokensResponse login(LoginRequest pedido) {
        Validador v = new Validador();
        String senha = lerSenha(v, pedido.password());
        v.lancarSeHouverErros();

        String identificador = primeiroPreenchido(pedido.email(), pedido.username());
        if (identificador.isEmpty()) {
            throw ErroApi.validacao(new Validador().erro("email", "Informe o e-mail.").erros());
        }
        Usuario usuario = autenticar(identificador, senha);
        if (usuario == null) {
            throw ErroApi.naoAutenticado(CREDENCIAIS_INVALIDAS);
        }
        return new TokensResponse(jwt.novoRenovacao(usuario.getId()), jwt.novoAcesso(usuario.getId()));
    }

    /**
     * Troca um refresh token por um novo par de tokens. O refresh usado vai para a lista
     * de revogados: reutilizá-lo depois dá erro (rotação com blacklist).
     */
    @Transactional
    public TokensResponse renovar(String refresh) {
        String token = exigirToken("refresh", refresh);
        Jwt lido = lerToken(token);
        if (!JwtService.TIPO_RENOVACAO.equals(lido.getClaimAsString("token_type"))) {
            throw ErroApi.tokenInvalido("Token tem tipo errado");
        }
        String jti = lido.getId();
        if (revogados.existsById(jti)) {
            throw ErroApi.tokenInvalido("Token está na blacklist");
        }
        UUID id = idDoToken(lido);
        Usuario usuario = id == null ? null : usuarios.findById(id).orElse(null);
        if (usuario == null || !usuario.isAtivo()) {
            throw ErroApi.naoAutenticado("Nenhuma conta ativa encontrada para o token fornecido.");
        }

        revogados.apagarExpirados(Instant.now());
        revogados.save(new TokenRevogado(jti, lido.getExpiresAt()));
        return new TokensResponse(jwt.novoRenovacao(id), jwt.novoAcesso(id));
    }

    /** Confere se um token (de acesso ou de renovação) ainda vale. */
    @Transactional(readOnly = true)
    public void verificar(String token) {
        Jwt lido = lerToken(exigirToken("token", token));
        if (lido.getId() != null && revogados.existsById(lido.getId())) {
            throw ErroApi.tokenInvalido("Token está na blacklist");
        }
    }

    private Jwt lerToken(String token) {
        try {
            return jwt.decodificar(token);
        } catch (JwtException e) {
            boolean expirado = e.getMessage() != null && e.getMessage().toLowerCase().contains("expired");
            throw ErroApi.tokenInvalido(expirado ? "Token está expirado" : "O token é inválido");
        }
    }

    private static UUID idDoToken(Jwt lido) {
        try {
            return UUID.fromString(lido.getClaimAsString("user_id"));
        } catch (IllegalArgumentException | NullPointerException e) {
            return null;
        }
    }

    private static String exigirToken(String campo, String valor) {
        Validador v = new Validador();
        if (valor == null) {
            v.erro(campo, Campos.OBRIGATORIO);
        } else if (valor.isBlank()) {
            v.erro(campo, Campos.EM_BRANCO);
        }
        v.lancarSeHouverErros();
        return valor.strip();
    }

    private static String lerSenha(Validador v, String bruta) {
        if (bruta == null) {
            v.erro("password", Campos.OBRIGATORIO);
            return null;
        }
        if (bruta.isBlank()) {
            v.erro("password", Campos.EM_BRANCO);
            return null;
        }
        return bruta.strip();
    }

    private static String primeiroPreenchido(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a.strip();
        }
        return b == null ? "" : b.strip();
    }
}
