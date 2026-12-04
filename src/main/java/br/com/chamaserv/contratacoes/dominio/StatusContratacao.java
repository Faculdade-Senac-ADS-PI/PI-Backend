package br.com.chamaserv.contratacoes.dominio;

import java.util.Arrays;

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

    /** Converte o texto; devolve null se não for um status conhecido. */
    public static StatusContratacao de(String valor) {
        return Arrays.stream(values()).filter(s -> s.valor.equals(valor)).findFirst().orElse(null);
    }
}
