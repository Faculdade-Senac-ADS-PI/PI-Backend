package br.com.chamaserv.contratacoes.infraestrutura;

import java.time.Instant;
import java.util.UUID;

import br.com.chamaserv.contratacoes.dominio.Avaliacao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Como uma avaliação é guardada no banco (tabela avaliacoes). Uma por pedido (chave única). */
@Entity
@Table(name = "avaliacoes")
public class AvaliacaoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contratacao_id", nullable = false, unique = true)
    private UUID contratacaoId;

    @Column(nullable = false)
    private short nota;

    @Column(nullable = false)
    private String comentario;

    @Column(nullable = false)
    private Instant criadoEm;

    protected AvaliacaoEntity() {
    }

    static AvaliacaoEntity de(Avaliacao a) {
        AvaliacaoEntity e = new AvaliacaoEntity();
        e.contratacaoId = a.contratacaoId();
        e.nota = (short) a.nota();
        e.comentario = a.comentario();
        e.criadoEm = a.criadoEm();
        return e;
    }

    Avaliacao paraDominio() {
        return Avaliacao.reconstituir(contratacaoId, nota, comentario, criadoEm);
    }

    UUID contratacaoId() {
        return contratacaoId;
    }
}
