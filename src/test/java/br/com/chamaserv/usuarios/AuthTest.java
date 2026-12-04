package br.com.chamaserv.usuarios;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import br.com.chamaserv.TesteApi;

/** Cadastro, login e tokens JWT (porta de RegistroLoginTests e LoginPorEmailERateLimitTests do Django). */
class AuthTest extends TesteApi {

    private static final String REGISTRO = "/api/v1/auth/register/";
    private static final String LOGIN = "/api/v1/auth/login/";
    private static final String REFRESH = "/api/v1/auth/token/refresh/";
    private static final String VERIFY = "/api/v1/auth/token/verify/";

    private Map<String, Object> dadosValidos() {
        return mapa("email", "maria@email.com", "username", "maria", "password", SENHA, "password2", SENHA,
                "first_name", "Maria", "last_name", "Souza", "tipo_usuario", "profissional");
    }

    private ResultActions logar(String identificador, String senha) throws Exception {
        return postJson(LOGIN, mapa("username", identificador, "password", senha));
    }

    @Test
    void ct01CadastroValidoELoginRetornaTokens() throws Exception {
        postJson(REGISTRO, dadosValidos())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.first_name").value("Maria"))
                .andExpect(jsonPath("$.tipo_usuario").value("profissional"));

        logar("maria", SENHA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access").isNotEmpty())
                .andExpect(jsonPath("$.refresh").isNotEmpty());
    }

    @Test
    void ct02EmailDuplicadoRejeitado() throws Exception {
        postJson(REGISTRO, dadosValidos());
        Map<String, Object> dados = dadosValidos();
        dados.put("username", "outra");
        postJson(REGISTRO, dados)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value(true))
                .andExpect(jsonPath("$.mensagem").value("Erro de validacao"))
                .andExpect(jsonPath("$.detalhes.email[0]").value("Este email ja esta em uso."));
    }

    @Test
    void ct02UsernameDuplicadoRejeitado() throws Exception {
        postJson(REGISTRO, dadosValidos());
        Map<String, Object> dados = dadosValidos();
        dados.put("email", "outra@email.com");
        postJson(REGISTRO, dados)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.username").exists());
    }

    @Test
    void senhasDiferentesRejeitadas() throws Exception {
        Map<String, Object> dados = dadosValidos();
        dados.put("password2", "Outra-Senha-2026");
        postJson(REGISTRO, dados)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.password2[0]").value("As senhas nao conferem."));
    }

    @Test
    void rn06SenhaArmazenadaComHash() throws Exception {
        postJson(REGISTRO, dadosValidos());
        Usuario usuario = usuarios.buscarPorIdentificador("maria").getFirst();
        assertThat(usuario.getPassword()).isNotEqualTo(SENHA);
        assertThat(encoder.matches(SENHA, usuario.getPassword())).isTrue();
    }

    @Test
    void senhaFracaEhRejeitadaComAsMensagensDoDjango() throws Exception {
        Map<String, Object> dados = dadosValidos();
        dados.put("password", "12345");
        dados.put("password2", "12345");
        postJson(REGISTRO, dados)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.password[0]")
                        .value("Esta senha é muito curta. Ela precisa conter pelo menos 8 caracteres."))
                .andExpect(jsonPath("$.detalhes.password[1]").value("Esta senha é muito comum."))
                .andExpect(jsonPath("$.detalhes.password[2]").value("Esta senha é inteiramente numérica."))
                .andExpect(jsonPath("$.detalhes.password[3]")
                        .value("Certifique-se de que este campo tenha mais de 8 caracteres."));
    }

    @Test
    void camposObrigatoriosAusentes() throws Exception {
        postJson(REGISTRO, mapa())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.email[0]").value("Este campo é obrigatório."))
                .andExpect(jsonPath("$.detalhes.password[0]").value("Este campo é obrigatório."))
                .andExpect(jsonPath("$.detalhes.first_name[0]").value("Este campo é obrigatório."));
    }

    @Test
    void loginComSenhaErradaRetorna401() throws Exception {
        postJson(REGISTRO, dadosValidos());
        logar("maria", "errada")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").value("E-mail ou senha incorretos."));
    }

    @Test
    void refreshEVerifyDeToken() throws Exception {
        postJson(REGISTRO, dadosValidos());
        ResultActions login = logar("maria", SENHA);
        String access = campo(login, "access");
        String refresh = campo(login, "refresh");

        postJson(VERIFY, mapa("token", access)).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        postJson(REFRESH, mapa("refresh", refresh))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access").isNotEmpty())
                .andExpect(jsonPath("$.refresh").isNotEmpty());
    }

    @Test
    void refreshGiraEOTokenAntigoNaoServeDeNovo() throws Exception {
        postJson(REGISTRO, dadosValidos());
        String refresh = campo(logar("maria", SENHA), "refresh");

        ResultActions primeira = postJson(REFRESH, mapa("refresh", refresh)).andExpect(status().isOk());
        String novoRefresh = campo(primeira, "refresh");
        assertThat(novoRefresh).isNotEqualTo(refresh);

        postJson(REFRESH, mapa("refresh", refresh))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detalhes.detail").value("Token está na blacklist"))
                .andExpect(jsonPath("$.detalhes.code").value("token_not_valid"));
        postJson(REFRESH, mapa("refresh", novoRefresh)).andExpect(status().isOk());
    }

    @Test
    void tokenDeAcessoNaoServeParaRenovarERefreshNaoServeParaAcessar() throws Exception {
        postJson(REGISTRO, dadosValidos());
        ResultActions login = logar("maria", SENHA);
        String access = campo(login, "access");
        String refresh = campo(login, "refresh");

        postJson(REFRESH, mapa("refresh", access))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detalhes.detail").value("Token tem tipo errado"));
        postJson(VERIFY, mapa("token", "lixo"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detalhes.detail").value("O token é inválido"));
        mvc.perform(get("/api/v1/auth/profile/").header("Authorization", "Bearer " + refresh))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenInvalidoRetorna401NoFormatoDaApi() throws Exception {
        mvc.perform(get("/api/v1/auth/profile/").header("Authorization", "Bearer isto-nao-e-um-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer realm=\"api\""))
                .andExpect(jsonPath("$.erro").value(true))
                .andExpect(jsonPath("$.status_code").value(401))
                .andExpect(jsonPath("$.detalhes.code").value("token_not_valid"));
    }

    @Test
    void tokenDeUsuarioDesativadoDeixaDeValer() throws Exception {
        Usuario usuario = criarUsuario("joao", "joao@email.com");
        String access = jwt.novoAcesso(usuario.getId());
        usuario.setAtivo(false);
        usuarios.saveAndFlush(usuario);

        mvc.perform(get("/api/v1/auth/profile/").header("Authorization", "Bearer " + access))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detalhes.code").value("user_inactive"));
    }

    @Test
    void tokenVencidoNoNavegadorNaoBloqueiaOLogin() throws Exception {
        criarUsuario("joao", "joao@email.com");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(LOGIN)
                        .header("Authorization", "Bearer token-vencido-qualquer")
                        .contentType("application/json")
                        .content(json.writeValueAsString(mapa("email", "joao@email.com", "password", SENHA))))
                .andExpect(status().isOk());
    }

    @Test
    void loginComEmailSemDiferenciarMaiusculas() throws Exception {
        criarUsuario("joao", "joao@email.com");
        postJson(LOGIN, mapa("email", "JOAO@email.com", "password", SENHA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access").isNotEmpty());
    }

    @Test
    void loginSemEmailPedeOEmail() throws Exception {
        postJson(LOGIN, mapa("password", SENHA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.email[0]").value("Informe o e-mail."));
    }

    @Test
    void cadastroSemUsernameUsaOEmail() throws Exception {
        postJson(REGISTRO, mapa("email", "Nova@Email.com", "password", SENHA, "password2", SENHA,
                "first_name", "Nova", "tipo_usuario", "cliente"))
                .andExpect(status().isCreated());

        Usuario usuario = usuarios.buscarPorIdentificador("nova@email.com").getFirst();
        assertThat(usuario.getUsername()).isEqualTo("nova@email.com");
        assertThat(usuario.getEmail()).isEqualTo("nova@email.com");
        assertThat(usuario.getTipoUsuario()).isEqualTo(TipoUsuario.CLIENTE);
    }

    @Test
    void tipoDeUsuarioPadraoEProfissional() throws Exception {
        postJson(REGISTRO, mapa("email", "a@email.com", "password", SENHA, "password2", SENHA, "first_name", "A"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo_usuario").value("profissional"));
    }

    @Test
    void erroDeLoginNaoRevelaSeEmailExiste() throws Exception {
        criarUsuario("joao", "joao@email.com");
        String existe = postJson(LOGIN, mapa("email", "joao@email.com", "password", "errada"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String naoExiste = postJson(LOGIN, mapa("email", "ninguem@email.com", "password", "errada"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertThat(existe).isEqualTo(naoExiste);
    }

    @Test
    void rateLimitDoLogin() throws Exception {
        criarUsuario("joao", "joao@email.com");
        // 5 tentativas por minuto; a 6ª é bloqueada com 429, mesmo com a senha certa.
        for (int i = 0; i < 5; i++) {
            postJson(LOGIN, mapa("email", "joao@email.com", "password", "errada"));
        }
        postJson(LOGIN, mapa("email", "joao@email.com", "password", SENHA))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status_code").value(429));
    }
}
