package br.com.chamaserv.servicos;

import java.util.Arrays;
import java.util.List;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Como o serviço é cobrado: preço fixo ou "a combinar". No banco e na API vai o texto em minúsculas. */
public enum TipoPreco {
    FIXO("fixo"),
    A_COMBINAR("a_combinar");

    private final String valor;

    TipoPreco(String valor) {
        this.valor = valor;
    }

    public String valor() {
        return valor;
    }

    public static TipoPreco de(String valor) {
        return Arrays.stream(values()).filter(t -> t.valor.equals(valor)).findFirst().orElse(null);
    }

    public static List<String> valores() {
        return Arrays.stream(values()).map(TipoPreco::valor).toList();
    }

    @Converter(autoApply = true)
    public static class Conversor implements AttributeConverter<TipoPreco, String> {

        @Override
        public String convertToDatabaseColumn(TipoPreco tipo) {
            return tipo == null ? null : tipo.valor;
        }

        @Override
        public TipoPreco convertToEntityAttribute(String valor) {
            return valor == null ? null : de(valor);
        }
    }
}
