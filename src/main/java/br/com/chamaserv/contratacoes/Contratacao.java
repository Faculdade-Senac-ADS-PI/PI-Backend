package br.com.chamaserv.contratacoes;

import java.time.Instant;
import java.util.UUID;

import br.com.chamaserv.servicos.Servico;
import br.com.chamaserv.usuarios.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * Pedido de contratação de um serviço feito por um cliente.
 * O pagamento é combinado fora da plataforma: nenhum dado financeiro é guardado.
 */
@Entity
@Table(name = "contratacoes")
public class Contratacao {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "servico_id")
    private Servico servico;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id")
    private Usuario cliente;

    /** Cópia do dono do serviço no momento do pedido. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profissional_id")
    private Usuario profissional;

    @Column(nullable = false)
    private String mensagem;

    @Column(nullable = false, length = 20)
    private StatusContratacao status = StatusContratacao.PENDENTE;

    @Column(nullable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    private Instant concluidaEm;

    @PrePersist
    void aoCriar() {
        Instant agora = Instant.now();
        criadoEm = agora;
        atualizadoEm = agora;
    }

    @PreUpdate
    void aoAtualizar() {
        atualizadoEm = Instant.now();
    }

    /** O papel da pessoa neste pedido: cliente, profissional ou null se ela não participa. */
    public Acao.Papel papelDe(Usuario usuario) {
        if (usuario.getId().equals(cliente.getId())) {
            return Acao.Papel.CLIENTE;
        }
        if (usuario.getId().equals(profissional.getId())) {
            return Acao.Papel.PROFISSIONAL;
        }
        return null;
    }

    public UUID getId() {
        return id;
    }

    public Servico getServico() {
        return servico;
    }

    public void setServico(Servico servico) {
        this.servico = servico;
    }

    public Usuario getCliente() {
        return cliente;
    }

    public void setCliente(Usuario cliente) {
        this.cliente = cliente;
    }

    public Usuario getProfissional() {
        return profissional;
    }

    public void setProfissional(Usuario profissional) {
        this.profissional = profissional;
    }

    public String getMensagem() {
        return mensagem;
    }

    public void setMensagem(String mensagem) {
        this.mensagem = mensagem;
    }

    public StatusContratacao getStatus() {
        return status;
    }

    public void setStatus(StatusContratacao status) {
        this.status = status;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    public Instant getConcluidaEm() {
        return concluidaEm;
    }

    public void setConcluidaEm(Instant concluidaEm) {
        this.concluidaEm = concluidaEm;
    }
}
