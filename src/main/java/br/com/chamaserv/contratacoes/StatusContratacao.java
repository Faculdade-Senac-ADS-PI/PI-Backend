package br.com.chamaserv.contratacoes;

import java.util.Arrays;
import java.util.List;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Situação de um pedido de contratação.
 *
 * <pre>
 *   pendente --(profissional aceita)--> aceita --(profissional conclui)--> concluida
 *      |                                  |
 *      |--(profissional recusa)--> recusada
 *      |--(cliente cancela)-----> cancelada <--(cliente cancela, se aceita)
 * </pre>
 */
public enum StatusContratacao {
    PENDENTE("pendente", "Pendente"),
    ACEITA("aceita", "Aceita"),
    RECUSADA("recusada", "Recusada"),
    CANCELADA("cancelada", "Cancelada"),
    CONCLUIDA("concluida", "Concluida");

    private final String valor;
    private final String rotulo;

    StatusContratacao(String valor, String rotulo) {
        this.valor = valor;
        this.rotulo = rotulo;
    }

    /** Texto usado no banco e na API (ex.: "pendente"). */
    public String valor() {
        return valor;
    }

    /** Texto para exibição (ex.: "Pendente"). */
    public String rotulo() {
        return rotulo;
    }

    public static StatusContratacao de(String valor) {
        return Arrays.stream(values()).filter(s -> s.valor.equals(valor)).findFirst().orElse(null);
    }

    public static List<String> valores() {
        return Arrays.stream(values()).map(StatusContratacao::valor).toList();
    }

    @Converter(autoApply = true)
    public static class Conversor implements AttributeConverter<StatusContratacao, String> {

        @Override
        public String convertToDatabaseColumn(StatusContratacao status) {
            return status == null ? null : status.valor;
        }

        @Override
        public StatusContratacao convertToEntityAttribute(String valor) {
            return valor == null ? null : de(valor);
        }
    }
}
