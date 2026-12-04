package br.com.chamaserv.contratacoes.infraestrutura;

import java.time.Instant;
import java.util.UUID;

import br.com.chamaserv.contratacoes.dominio.Contratacao;
import br.com.chamaserv.contratacoes.dominio.StatusContratacao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Como um pedido é guardado no banco (tabela contratacoes). É só o "formato de gravação": as regras
 * ficam na classe de domínio {@link Contratacao}. Os ids de serviço e pessoas são colunas simples,
 * sem depender das entidades de outros módulos.
 */
@Entity
@Table(name = "contratacoes")
public class ContratacaoEntity {

    @Id
    private UUID id;

    @Column(name = "servico_id", nullable = false)
    private UUID servicoId;

    @Column(name = "cliente_id", nullable = false)
    private UUID clienteId;

    @Column(name = "profissional_id", nullable = false)
    private UUID profissionalId;

    @Column(nullable = false)
    private String mensagem;

    @Column(nullable = false, length = 20)
    private StatusContratacao status;

    @Column(nullable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    private Instant concluidaEm;

    protected ContratacaoEntity() {
    }

    static ContratacaoEntity de(Contratacao c) {
        ContratacaoEntity e = new ContratacaoEntity();
        e.id = c.id();
        e.servicoId = c.servicoId();
        e.clienteId = c.clienteId();
        e.profissionalId = c.profissionalId();
        e.mensagem = c.mensagem();
        e.status = c.status();
        e.criadoEm = c.criadoEm();
        e.atualizadoEm = c.atualizadoEm();
        e.concluidaEm = c.concluidaEm();
        return e;
    }

    Contratacao paraDominio() {
        return Contratacao.reconstituir(id, servicoId, clienteId, profissionalId, mensagem, status, criadoEm,
                atualizadoEm, concluidaEm);
    }
}
