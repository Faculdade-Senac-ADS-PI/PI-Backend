package br.com.chamaserv.contratacoes.dominio;

import java.util.List;

/**
 * Violação de uma regra de negócio das contratações. O domínio não conhece HTTP: quem chama
 * (a camada web) decide como transformar isto em resposta (404, 403 ou 400).
 */
public class ContratacaoExcecao extends RuntimeException {

    public enum Tipo {
        /** O pedido não existe ou a pessoa não participa dele. */
        NAO_ENCONTRADA,
        /** A pessoa participa, mas não tem o papel que a ação exige. */
        SEM_PERMISSAO,
        /** Dados ou estado do pedido não permitem a operação. */
        INVALIDA
    }

    /**
     * Erro ligado a um campo. "textoSimples" indica o formato na resposta:
     * {"campo": "mensagem"} (true) ou {"campo": ["mensagem"]} (false).
     */
    public record ErroDeCampo(String campo, String mensagem, boolean textoSimples) {

        public static ErroDeCampo lista(String campo, String mensagem) {
            return new ErroDeCampo(campo, mensagem, false);
        }

        public static ErroDeCampo texto(String campo, String mensagem) {
            return new ErroDeCampo(campo, mensagem, true);
        }
    }

    private final Tipo tipo;
    private final transient List<ErroDeCampo> erros;

    private ContratacaoExcecao(Tipo tipo, String mensagem, List<ErroDeCampo> erros) {
        super(mensagem, null, false, false); // erro esperado: sem stack trace
        this.tipo = tipo;
        this.erros = erros;
    }

    public static ContratacaoExcecao naoEncontrada() {
        return new ContratacaoExcecao(Tipo.NAO_ENCONTRADA, null, List.of());
    }

    public static ContratacaoExcecao semPermissao(String mensagem) {
        return new ContratacaoExcecao(Tipo.SEM_PERMISSAO, mensagem, List.of());
    }

    public static ContratacaoExcecao invalida(List<ErroDeCampo> erros) {
        return new ContratacaoExcecao(Tipo.INVALIDA, "Erro de validacao", erros);
    }

    public static ContratacaoExcecao invalida(String campo, String mensagem) {
        return invalida(List.of(ErroDeCampo.lista(campo, mensagem)));
    }

    public static ContratacaoExcecao invalidaTexto(String campo, String mensagem) {
        return invalida(List.of(ErroDeCampo.texto(campo, mensagem)));
    }

    public Tipo tipo() {
        return tipo;
    }

    public List<ErroDeCampo> erros() {
        return erros;
    }
}
