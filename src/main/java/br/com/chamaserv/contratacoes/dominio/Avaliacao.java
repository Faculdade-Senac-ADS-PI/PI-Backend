package br.com.chamaserv.contratacoes.dominio;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import br.com.chamaserv.contratacoes.dominio.ContratacaoExcecao.ErroDeCampo;

/**
 * Avaliação do cliente sobre uma contratação concluída: nota de 1 a 5 e um comentário opcional.
 * Quem pode avaliar (e quando) é decidido por {@link Contratacao#avaliar}.
 */
public final class Avaliacao {

    public static final int NOTA_MINIMA = 1;
    public static final int NOTA_MAXIMA = 5;
    public static final int COMENTARIO_MAXIMO = 1000;

    private final UUID contratacaoId;
    private final int nota;
    private final String comentario;
    private final Instant criadoEm;

    private Avaliacao(UUID contratacaoId, int nota, String comentario, Instant criadoEm) {
        this.contratacaoId = contratacaoId;
        this.nota = nota;
        this.comentario = comentario;
        this.criadoEm = criadoEm;
    }

    /**
     * Valida os valores recebidos (ainda em texto, como chegaram) e cria a avaliação.
     * Todos os erros de campo são devolvidos juntos.
     */
    static Avaliacao criar(UUID contratacaoId, String notaCrua, String comentarioCru, Instant agora) {
        List<ErroDeCampo> erros = new ArrayList<>();

        int nota = 0;
        if (notaCrua == null) {
            erros.add(ErroDeCampo.lista("nota", "Este campo é obrigatório."));
        } else {
            try {
                nota = Integer.parseInt(notaCrua.strip());
                if (nota < NOTA_MINIMA) {
                    erros.add(ErroDeCampo.lista("nota",
                            "Certifique-se de que este valor seja maior ou igual a " + NOTA_MINIMA + "."));
                } else if (nota > NOTA_MAXIMA) {
                    erros.add(ErroDeCampo.lista("nota",
                            "Certifique-se de que este valor seja menor ou igual a " + NOTA_MAXIMA + "."));
                }
            } catch (NumberFormatException e) {
                erros.add(ErroDeCampo.lista("nota", "Um número inteiro válido é requerido."));
            }
        }

        String comentario = comentarioCru == null ? "" : comentarioCru.strip();
        if (comentario.length() > COMENTARIO_MAXIMO) {
            erros.add(ErroDeCampo.lista("comentario",
                    "Certifique-se de que este campo não tenha mais de " + COMENTARIO_MAXIMO + " caracteres."));
        }

        if (!erros.isEmpty()) {
            throw ContratacaoExcecao.invalida(erros);
        }
        return new Avaliacao(contratacaoId, nota, comentario, agora);
    }

    /** Recria uma avaliação já gravada (usado pela camada de persistência). */
    public static Avaliacao reconstituir(UUID contratacaoId, int nota, String comentario, Instant criadoEm) {
        return new Avaliacao(contratacaoId, nota, comentario, criadoEm);
    }

    public UUID contratacaoId() {
        return contratacaoId;
    }

    public int nota() {
        return nota;
    }

    public String comentario() {
        return comentario;
    }

    public Instant criadoEm() {
        return criadoEm;
    }
}
