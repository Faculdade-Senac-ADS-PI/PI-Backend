package br.com.chamaserv.usuarios;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.chamaserv.usuarios.dto.AlterarSenhaRequest;
import br.com.chamaserv.usuarios.dto.LoginRequest;
import br.com.chamaserv.usuarios.dto.RegistroRequest;
import br.com.chamaserv.usuarios.dto.RegistroResponse;
import br.com.chamaserv.usuarios.dto.RenovarRequest;
import br.com.chamaserv.usuarios.dto.TokensResponse;
import br.com.chamaserv.usuarios.dto.VerificarRequest;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Cadastro, login, tokens e troca de senha (rotas /api/v1/auth/...). */
@Tag(name = "auth", description = "Cadastro, login e tokens")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final UsuarioService usuarios;
    private final AuthService auth;

    public AuthController(UsuarioService usuarios, AuthService auth) {
        this.usuarios = usuarios;
        this.auth = auth;
    }

    /** Cria a conta. Depois o usuário faz login para receber os tokens. */
    @PostMapping("/register/")
    public ResponseEntity<RegistroResponse> registrar(@RequestBody RegistroRequest pedido) {
        Usuario criado = usuarios.registrar(pedido);
        return ResponseEntity.status(HttpStatus.CREATED).body(RegistroResponse.de(criado));
    }

    /** Login com e-mail (ou username) e senha. Devolve {refresh, access}. */
    @PostMapping("/login/")
    public TokensResponse login(@RequestBody LoginRequest pedido) {
        return auth.login(pedido);
    }

    /** Troca um refresh token por um novo par de tokens (o refresh antigo deixa de valer). */
    @PostMapping("/token/refresh/")
    public TokensResponse renovar(@RequestBody RenovarRequest pedido) {
        TokensResponse novos = auth.renovar(pedido.refresh());
        return new TokensResponse(novos.refresh(), novos.access());
    }

    /** Confere se um token ainda vale. Devolve {}. */
    @PostMapping("/token/verify/")
    public Map<String, Object> verificar(@RequestBody VerificarRequest pedido) {
        auth.verificar(pedido.token());
        return Map.of();
    }

    @PostMapping("/change-password/")
    public Map<String, String> alterarSenha(@AuthenticationPrincipal Usuario usuario,
            @RequestBody AlterarSenhaRequest pedido) {
        usuarios.alterarSenha(usuario.getId(), pedido);
        return Map.of("mensagem", "Senha alterada com sucesso.");
    }
}
