package br.com.chamaserv.contratacoes.aplicacao;

import java.util.UUID;

/** O que as contratações precisam saber de uma pessoa. Telefone e e-mail só são exibidos se o contato estiver liberado. */
public record PessoaInfo(UUID id, String nome, String fotoUrl, String telefone, String email,
        boolean aceitandoPedidos) {
}
