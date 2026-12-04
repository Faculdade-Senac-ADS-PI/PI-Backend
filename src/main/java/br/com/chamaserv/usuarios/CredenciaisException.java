package br.com.chamaserv.usuarios;

import org.springframework.security.core.AuthenticationException;

/** Token válido, mas o usuário dele não pode mais acessar (não existe ou foi desativado). */
public class CredenciaisException extends AuthenticationException {

    private final String detalhe;
    private final String codigo;

    public CredenciaisException(String detalhe, String codigo) {
        super(detalhe);
        this.detalhe = detalhe;
        this.codigo = codigo;
    }

    public String getDetalhe() {
        return detalhe;
    }

    public String getCodigo() {
        return codigo;
    }
}
