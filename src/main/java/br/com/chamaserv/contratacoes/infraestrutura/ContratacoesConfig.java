package br.com.chamaserv.contratacoes.infraestrutura;

import java.time.Clock;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import br.com.chamaserv.contratacoes.aplicacao.AvaliacaoRepositorio;
import br.com.chamaserv.contratacoes.aplicacao.AvaliarContratacao;
import br.com.chamaserv.contratacoes.aplicacao.ContratacaoRepositorio;
import br.com.chamaserv.contratacoes.aplicacao.CriarContratacao;
import br.com.chamaserv.contratacoes.aplicacao.DetalharContratacao;
import br.com.chamaserv.contratacoes.aplicacao.ExecutarAcao;
import br.com.chamaserv.contratacoes.aplicacao.ListarContratacoes;
import br.com.chamaserv.contratacoes.aplicacao.MontadorDeDetalhes;
import br.com.chamaserv.contratacoes.aplicacao.PessoaConsulta;
import br.com.chamaserv.contratacoes.aplicacao.ServicoConsulta;
import br.com.chamaserv.contratacoes.aplicacao.Transacao;

/**
 * Liga as peças: a camada de aplicação não conhece o Spring (não tem anotações), então é aqui, na borda,
 * que os casos de uso são criados e recebem as implementações das portas.
 */
@Configuration
class ContratacoesConfig {

    @Bean
    @ConditionalOnMissingBean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    MontadorDeDetalhes montadorDeDetalhes(AvaliacaoRepositorio avaliacoes, ServicoConsulta servicos,
            PessoaConsulta pessoas) {
        return new MontadorDeDetalhes(avaliacoes, servicos, pessoas);
    }

    @Bean
    CriarContratacao criarContratacao(ContratacaoRepositorio contratacoes, ServicoConsulta servicos,
            PessoaConsulta pessoas, MontadorDeDetalhes montador, Transacao transacao, Clock relogio) {
        return new CriarContratacao(contratacoes, servicos, pessoas, montador, transacao, relogio);
    }

    @Bean
    ExecutarAcao executarAcao(ContratacaoRepositorio contratacoes, MontadorDeDetalhes montador,
            Transacao transacao, Clock relogio) {
        return new ExecutarAcao(contratacoes, montador, transacao, relogio);
    }

    @Bean
    AvaliarContratacao avaliarContratacao(ContratacaoRepositorio contratacoes, AvaliacaoRepositorio avaliacoes,
            MontadorDeDetalhes montador, Transacao transacao, Clock relogio) {
        return new AvaliarContratacao(contratacoes, avaliacoes, montador, transacao, relogio);
    }

    @Bean
    DetalharContratacao detalharContratacao(ContratacaoRepositorio contratacoes, MontadorDeDetalhes montador,
            Transacao transacao) {
        return new DetalharContratacao(contratacoes, montador, transacao);
    }

    @Bean
    ListarContratacoes listarContratacoes(ContratacaoRepositorio contratacoes, MontadorDeDetalhes montador,
            Transacao transacao) {
        return new ListarContratacoes(contratacoes, montador, transacao);
    }
}
