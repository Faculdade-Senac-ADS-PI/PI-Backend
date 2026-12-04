package br.com.chamaserv.contratacoes.aplicacao;

import java.math.BigDecimal;
import java.util.UUID;

/** O que as contratações precisam saber de um serviço (quem o publicou, se está ativo, preço...). */
public record ServicoInfo(UUID id, String titulo, String categoria, BigDecimal preco, boolean ativo,
        UUID profissionalId) {
}
