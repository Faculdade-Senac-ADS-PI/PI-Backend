package br.com.chamaserv.contratacoes.dominio;

/** O lado do pedido em que uma pessoa está. */
public enum Papel {
    CLIENTE("cliente"),
    PROFISSIONAL("profissional");

    private final String valor;

    Papel(String valor) {
        this.valor = valor;
    }

    /** Texto usado na API (ex.: "cliente"). */
    public String valor() {
        return valor;
    }

    /** Converte o texto da API; devolve null se não for um papel conhecido. */
    public static Papel de(String valor) {
        for (Papel p : values()) {
            if (p.valor.equals(valor)) {
                return p;
            }
        }
        return null;
    }
}
