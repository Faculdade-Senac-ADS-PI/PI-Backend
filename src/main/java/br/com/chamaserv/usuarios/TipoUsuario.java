package br.com.chamaserv.usuarios;

import java.util.Arrays;
import java.util.List;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Tipos de usuário da plataforma. No banco e na API o valor é o texto em minúsculas. */
public enum TipoUsuario {
    CLIENTE("cliente"),
    PROFISSIONAL("profissional"),
    EMPRESA("empresa");

    private final String valor;

    TipoUsuario(String valor) {
        this.valor = valor;
    }

    public String valor() {
        return valor;
    }

    /** Profissionais e empresas podem publicar serviços. */
    public boolean ehPrestador() {
        return this != CLIENTE;
    }

    public static TipoUsuario de(String valor) {
        return Arrays.stream(values()).filter(t -> t.valor.equals(valor)).findFirst().orElse(null);
    }

    public static List<String> valores() {
        return Arrays.stream(values()).map(TipoUsuario::valor).toList();
    }

    /** Converte entre o enum e o texto gravado no banco. */
    @Converter(autoApply = true)
    public static class Conversor implements AttributeConverter<TipoUsuario, String> {

        @Override
        public String convertToDatabaseColumn(TipoUsuario tipo) {
            return tipo == null ? null : tipo.valor;
        }

        @Override
        public TipoUsuario convertToEntityAttribute(String valor) {
            return valor == null ? null : de(valor);
        }
    }
}
