package br.com.chamaserv.contratacoes.web;

import br.com.chamaserv.contratacoes.aplicacao.ContratacaoDetalhada;
import br.com.chamaserv.contratacoes.aplicacao.PessoaInfo;
import br.com.chamaserv.contratacoes.aplicacao.ServicoInfo;
import br.com.chamaserv.contratacoes.dominio.Avaliacao;
import br.com.chamaserv.contratacoes.dominio.Contratacao;
import br.com.chamaserv.core.Fmt;

/** Transforma o resultado de um caso de uso no JSON da API (nomes e formatos que o frontend espera). */
final class ContratacaoMapeador {

    private ContratacaoMapeador() {
    }

    static ContratacaoResponse paraResposta(ContratacaoDetalhada d) {
        Contratacao c = d.contratacao();
        ServicoInfo s = d.servico();
        Avaliacao a = d.avaliacao();
        return new ContratacaoResponse(
                c.id(),
                c.status().valor(),
                c.status().rotulo(),
                c.mensagem(),
                Fmt.dataHora(c.criadoEm()),
                Fmt.dataHora(c.atualizadoEm()),
                Fmt.dataHora(c.concluidaEm()),
                new ContratacaoResponse.ServicoResumo(s.id(), s.titulo(), s.categoria(),
                        s.preco() == null ? null : s.preco().doubleValue(), Fmt.preco(s.preco())),
                pessoa(d.cliente(), d.contatoLiberado()),
                pessoa(d.profissional(), d.contatoLiberado()),
                a == null ? null : new ContratacaoResponse.AvaliacaoResumo(a.nota(), a.comentario(),
                        Fmt.dataHoraUtc(a.criadoEm())),
                d.papel() == null ? null : d.papel().valor(),
                d.acoes());
    }

    /** Telefone e e-mail só entram na resposta quando o contato foi liberado (as chaves nem aparecem antes). */
    private static ContratacaoResponse.Pessoa pessoa(PessoaInfo p, boolean comContato) {
        return new ContratacaoResponse.Pessoa(p.id(), p.nome(), p.fotoUrl(),
                comContato ? p.telefone() : null, comContato ? p.email() : null);
    }
}
