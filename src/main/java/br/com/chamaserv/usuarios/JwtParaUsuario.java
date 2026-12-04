package br.com.chamaserv.usuarios;

import java.util.UUID;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Transforma um JWT válido no Usuario autenticado. Se o usuário foi desativado
 * (ex.: excluiu a conta), o token deixa de valer na hora, como no simplejwt.
 */
@Component
public class JwtParaUsuario implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UsuarioRepository usuarios;

    public JwtParaUsuario(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        UUID id;
        try {
            id = UUID.fromString(jwt.getClaimAsString("user_id"));
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new CredenciaisException("O token não contém nenhuma identificação de usuário reconhecível",
                    "token_not_valid");
        }
        Usuario usuario = usuarios.findById(id)
                .orElseThrow(() -> new CredenciaisException("Usuário não encontrado", "user_not_found"));
        if (!usuario.isAtivo()) {
            throw new CredenciaisException("Usuário está inativo", "user_inactive");
        }
        return new UsuarioAutenticado(usuario);
    }
}
