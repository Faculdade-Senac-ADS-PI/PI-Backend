package br.com.chamaserv.usuarios;

import java.util.List;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Autenticação de uma requisição com token válido. O "principal" é o próprio Usuario,
 * então os controllers recebem o usuário logado com @AuthenticationPrincipal Usuario.
 */
public class UsuarioAutenticado extends AbstractAuthenticationToken {

    private final transient Usuario usuario;

    public UsuarioAutenticado(Usuario usuario) {
        super(List.of(new SimpleGrantedAuthority("ROLE_USER")));
        this.usuario = usuario;
        setAuthenticated(true);
    }

    @Override
    public Object getCredentials() {
        return null;
    }

    @Override
    public Object getPrincipal() {
        return usuario;
    }
}
