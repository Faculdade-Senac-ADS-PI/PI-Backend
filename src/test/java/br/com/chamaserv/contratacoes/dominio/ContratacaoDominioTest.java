package br.com.chamaserv.contratacoes.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.chamaserv.contratacoes.dominio.ContratacaoExcecao.Tipo;

/**
 * Regras de negócio das contratações em Java puro: sem Spring, sem banco, sem HTTP.
 * Rodam em milissegundos, por isso dá para cobrir muitos cenários.
 */
class ContratacaoDominioTest {

    static final Instant AGORA = Instant.parse("2026-12-04T12:00:00Z");

    UUID servico = UUID.randomUUID();
    UUID cliente = UUID.randomUUID();
    UUID profissional = UUID.randomUUID();
    UUID intruso = UUID.randomUUID();

    private Contratacao pendente() {
        return Contratacao.nova(servico, cliente, profissional, "  Preciso trocar o chuveiro  ", AGORA);
    }

    private Contratacao concluida() {
        Contratacao c = pendente();
        c.executar(Acao.ACEITAR, profissional, AGORA);
        c.executar(Acao.CONCLUIR, profissional, AGORA);
        return c;
    }

    private static Tipo tipoDe(Runnable acao) {
        return assertThatThrownBy(acao::run).isInstanceOf(ContratacaoExcecao.class)
                .actual() instanceof ContratacaoExcecao e ? e.tipo() : null;
    }

    // --- criação -----------------------------------------------------------

    @Test
    void pedidoNovoComecaPendenteECortaEspacosDaMensagem() {
        Contratacao c = pendente();
        assertThat(c.status()).isEqualTo(StatusContratacao.PENDENTE);
        assertThat(c.mensagem()).isEqualTo("Preciso trocar o chuveiro");
        assertThat(c.concluidaEm()).isNull();
        assertThat(c.id()).isNotNull();
    }

    @Test
    void mensagemPrecisaTerEntre10E1000Caracteres() {
        assertThat(Contratacao.validarMensagem(null)).isEqualTo("Este campo é obrigatório.");
        assertThat(Contratacao.validarMensagem("   ")).isEqualTo("Este campo não pode ser em branco.");
        assertThat(Contratacao.validarMensagem("oi")).isEqualTo("Descreva o que voce precisa (minimo de 10 caracteres).");
        assertThat(Contratacao.validarMensagem("x".repeat(1001)))
                .isEqualTo("Certifique-se de que este campo não tenha mais de 1000 caracteres.");
        assertThat(Contratacao.validarMensagem("x".repeat(10))).isNull();
        assertThat(Contratacao.validarMensagem("  " + "x".repeat(9) + "  ")).isNotNull(); // espaços não contam
    }

    @Test
    void naoCriaPedidoComMensagemInvalida() {
        assertThat(tipoDe(() -> Contratacao.nova(servico, cliente, profissional, "oi", AGORA)))
                .isEqualTo(Tipo.INVALIDA);
    }

    // --- papéis e contato --------------------------------------------------

    @Test
    void cadaPessoaTemSeuPapel() {
        Contratacao c = pendente();
        assertThat(c.papelDe(cliente)).isEqualTo(Papel.CLIENTE);
        assertThat(c.papelDe(profissional)).isEqualTo(Papel.PROFISSIONAL);
        assertThat(c.papelDe(intruso)).isNull();
    }

    @Test
    void contatoSoELiberadoDepoisDoAceite() {
        Contratacao c = pendente();
        assertThat(c.contatoLiberado()).isFalse();
        c.executar(Acao.ACEITAR, profissional, AGORA);
        assertThat(c.contatoLiberado()).isTrue();
        c.executar(Acao.CONCLUIR, profissional, AGORA);
        assertThat(c.contatoLiberado()).isTrue();
    }

    @Test
    void contatoNaoEliberadoSeRecusadoOuCancelado() {
        Contratacao recusada = pendente();
        recusada.executar(Acao.RECUSAR, profissional, AGORA);
        assertThat(recusada.contatoLiberado()).isFalse();

        Contratacao cancelada = pendente();
        cancelada.executar(Acao.CANCELAR, cliente, AGORA);
        assertThat(cancelada.contatoLiberado()).isFalse();
    }

    // --- máquina de estados ------------------------------------------------

    @Test
    void fluxoFelizAteConcluir() {
        Contratacao c = pendente();
        c.executar(Acao.ACEITAR, profissional, AGORA);
        assertThat(c.status()).isEqualTo(StatusContratacao.ACEITA);

        Instant depois = AGORA.plusSeconds(60);
        c.executar(Acao.CONCLUIR, profissional, depois);
        assertThat(c.status()).isEqualTo(StatusContratacao.CONCLUIDA);
        assertThat(c.concluidaEm()).isEqualTo(depois);
        assertThat(c.atualizadoEm()).isEqualTo(depois);
    }

    @Test
    void clientePodeCancelarPendenteEAceito() {
        Contratacao pendente = pendente();
        pendente.executar(Acao.CANCELAR, cliente, AGORA);
        assertThat(pendente.status()).isEqualTo(StatusContratacao.CANCELADA);

        Contratacao aceita = pendente();
        aceita.executar(Acao.ACEITAR, profissional, AGORA);
        aceita.executar(Acao.CANCELAR, cliente, AGORA);
        assertThat(aceita.status()).isEqualTo(StatusContratacao.CANCELADA);
    }

    @Test
    void naoSaiDeUmEstadoFinal() {
        Contratacao recusada = pendente();
        recusada.executar(Acao.RECUSAR, profissional, AGORA);
        for (Acao acao : Acao.values()) {
            UUID quem = acao.quem() == Papel.CLIENTE ? cliente : profissional;
            assertThat(tipoDe(() -> recusada.executar(acao, quem, AGORA))).isEqualTo(Tipo.INVALIDA);
        }
    }

    @Test
    void mensagemDeErroDeStatusNomeiaAAcaoEOEstado() {
        Contratacao c = pendente();
        assertThatThrownBy(() -> c.executar(Acao.CONCLUIR, profissional, AGORA))
                .isInstanceOfSatisfying(ContratacaoExcecao.class, e -> {
                    assertThat(e.erros()).hasSize(1);
                    assertThat(e.erros().getFirst().campo()).isEqualTo("status");
                    assertThat(e.erros().getFirst().mensagem())
                            .isEqualTo("Nao e possivel concluir uma contratacao pendente.");
                    assertThat(e.erros().getFirst().textoSimples()).isTrue();
                });
    }

    @Test
    void ordemDasConferenciasNaoEncontradaDepoisPermissaoDepoisStatus() {
        Contratacao c = pendente();
        // quem não participa: 404, mesmo que a ação fosse inválida para o status
        assertThat(tipoDe(() -> c.executar(Acao.CONCLUIR, intruso, AGORA))).isEqualTo(Tipo.NAO_ENCONTRADA);
        // participa, mas com o papel errado: 403 (antes de olhar o status)
        assertThat(tipoDe(() -> c.executar(Acao.CONCLUIR, cliente, AGORA))).isEqualTo(Tipo.SEM_PERMISSAO);
        // papel certo, status errado: 400
        assertThat(tipoDe(() -> c.executar(Acao.CONCLUIR, profissional, AGORA))).isEqualTo(Tipo.INVALIDA);
    }

    // --- ações disponíveis -------------------------------------------------

    @Test
    void acoesDisponiveisPorPapelEStatus() {
        Contratacao c = pendente();
        assertThat(c.acoesDisponiveis(Papel.PROFISSIONAL, false)).containsExactly("aceitar", "recusar");
        assertThat(c.acoesDisponiveis(Papel.CLIENTE, false)).containsExactly("cancelar");

        c.executar(Acao.ACEITAR, profissional, AGORA);
        assertThat(c.acoesDisponiveis(Papel.PROFISSIONAL, false)).containsExactly("concluir");
        assertThat(c.acoesDisponiveis(Papel.CLIENTE, false)).containsExactly("cancelar");

        c.executar(Acao.CONCLUIR, profissional, AGORA);
        assertThat(c.acoesDisponiveis(Papel.PROFISSIONAL, false)).isEmpty();
        assertThat(c.acoesDisponiveis(Papel.CLIENTE, false)).containsExactly("avaliar");
        assertThat(c.acoesDisponiveis(Papel.CLIENTE, true)).isEmpty();
    }

    // --- avaliação ---------------------------------------------------------

    @Test
    void clienteAvaliaPedidoConcluido() {
        Avaliacao a = concluida().avaliar(cliente, "5", "  Ótimo  ", false, AGORA);
        assertThat(a.nota()).isEqualTo(5);
        assertThat(a.comentario()).isEqualTo("Ótimo");
        assertThat(a.criadoEm()).isEqualTo(AGORA);
    }

    @Test
    void comentarioEOpcional() {
        assertThat(concluida().avaliar(cliente, "3", null, false, AGORA).comentario()).isEmpty();
    }

    @Test
    void avaliarExigeClienteConcluidoENaoAvaliado() {
        assertThat(tipoDe(() -> concluida().avaliar(intruso, "5", null, false, AGORA))).isEqualTo(Tipo.NAO_ENCONTRADA);
        assertThat(tipoDe(() -> concluida().avaliar(profissional, "5", null, false, AGORA)))
                .isEqualTo(Tipo.SEM_PERMISSAO);
        assertThat(tipoDe(() -> pendente().avaliar(cliente, "5", null, false, AGORA))).isEqualTo(Tipo.INVALIDA);
        assertThat(tipoDe(() -> concluida().avaliar(cliente, "5", null, true, AGORA))).isEqualTo(Tipo.INVALIDA);
    }

    @Test
    void notaPrecisaSerInteiraEntre1E5() {
        Contratacao c = concluida();
        for (String ruim : new String[] {null, "0", "6", "-1", "abc", "4.5", ""}) {
            assertThatThrownBy(() -> c.avaliar(cliente, ruim, null, false, AGORA))
                    .as("nota %s", ruim)
                    .isInstanceOfSatisfying(ContratacaoExcecao.class, e -> {
                        assertThat(e.tipo()).isEqualTo(Tipo.INVALIDA);
                        assertThat(e.erros().getFirst().campo()).isEqualTo("nota");
                    });
        }
        for (String boa : new String[] {"1", "2", "3", "4", "5", " 5 "}) {
            assertThat(c.avaliar(cliente, boa, null, false, AGORA).nota()).isBetween(1, 5);
        }
    }

    @Test
    void comentarioMuitoLongoERejeitado() {
        assertThat(tipoDe(() -> concluida().avaliar(cliente, "5", "x".repeat(1001), false, AGORA)))
                .isEqualTo(Tipo.INVALIDA);
    }

    @Test
    void errosDeNotaEComentarioSaemJuntos() {
        assertThatThrownBy(() -> concluida().avaliar(cliente, "9", "x".repeat(1001), false, AGORA))
                .isInstanceOfSatisfying(ContratacaoExcecao.class,
                        e -> assertThat(e.erros()).extracting(ContratacaoExcecao.ErroDeCampo::campo)
                                .containsExactly("nota", "comentario"));
    }
}
