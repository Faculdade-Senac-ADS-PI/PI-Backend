package br.com.chamaserv.contratacoes.aplicacao;

import java.util.List;

/** Uma página de resultados e o total de itens existentes (sem depender de nenhum framework). */
public record ResultadoPaginado<T>(List<T> itens, long total) {
}
