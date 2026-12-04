package br.com.chamaserv.usuarios;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Usuário da plataforma (cliente, profissional ou empresa).
 * Equivale ao modelo Usuario do Django (AbstractUser + campos de perfil).
 */
@Entity
@Table(name = "usuarios")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 150)
    private String username;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false, length = 150)
    private String firstName = "";

    @Column(nullable = false, length = 150)
    private String lastName = "";

    @Column(nullable = false, length = 254)
    private String email = "";

    @Column(name = "is_active", nullable = false)
    private boolean ativo = true;

    @Column(name = "is_staff", nullable = false)
    private boolean staff = false;

    @Column(name = "is_superuser", nullable = false)
    private boolean superuser = false;

    private Instant lastLogin;

    @Column(nullable = false)
    private Instant dateJoined;

    @Column(nullable = false, length = 20)
    private TipoUsuario tipoUsuario = TipoUsuario.PROFISSIONAL;

    @Column(nullable = false, length = 20)
    private String telefone = "";

    @Column(nullable = false)
    private String bio = "";

    @Column(nullable = false, length = 200)
    private String endereco = "";

    @Column(length = 255)
    private String fotoPerfil;

    @Column(nullable = false, length = 100)
    private String profissao = "";

    private Short anosExperiencia;

    @Column(nullable = false)
    private boolean aceitandoPedidos = true;

    private LocalDate dataNascimento;

    @PrePersist
    void aoCriar() {
        if (dateJoined == null) {
            dateJoined = Instant.now();
        }
    }

    /** Nome completo ("Maria Souza"), ou vazio quando não há nome. */
    public String nomeCompleto() {
        return (firstName + " " + lastName).strip();
    }

    public boolean ehPrestador() {
        return tipoUsuario != null && tipoUsuario.ehPrestador();
    }

    public UUID getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public boolean isStaff() {
        return staff;
    }

    public boolean isSuperuser() {
        return superuser;
    }

    public Instant getLastLogin() {
        return lastLogin;
    }

    public Instant getDateJoined() {
        return dateJoined;
    }

    public TipoUsuario getTipoUsuario() {
        return tipoUsuario;
    }

    public void setTipoUsuario(TipoUsuario tipoUsuario) {
        this.tipoUsuario = tipoUsuario;
    }

    public String getTelefone() {
        return telefone;
    }

    public void setTelefone(String telefone) {
        this.telefone = telefone;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public String getEndereco() {
        return endereco;
    }

    public void setEndereco(String endereco) {
        this.endereco = endereco;
    }

    public String getFotoPerfil() {
        return fotoPerfil;
    }

    public void setFotoPerfil(String fotoPerfil) {
        this.fotoPerfil = fotoPerfil;
    }

    public String getProfissao() {
        return profissao;
    }

    public void setProfissao(String profissao) {
        this.profissao = profissao;
    }

    public Short getAnosExperiencia() {
        return anosExperiencia;
    }

    public void setAnosExperiencia(Short anosExperiencia) {
        this.anosExperiencia = anosExperiencia;
    }

    public boolean isAceitandoPedidos() {
        return aceitandoPedidos;
    }

    public void setAceitandoPedidos(boolean aceitandoPedidos) {
        this.aceitandoPedidos = aceitandoPedidos;
    }

    public LocalDate getDataNascimento() {
        return dataNascimento;
    }

    public void setDataNascimento(LocalDate dataNascimento) {
        this.dataNascimento = dataNascimento;
    }
}
