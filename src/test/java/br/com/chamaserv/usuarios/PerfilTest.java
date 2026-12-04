package br.com.chamaserv.usuarios;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import br.com.chamaserv.TesteApi;

/** Perfil, troca de senha e exclusão de conta (porta de PerfilTests e ExclusaoDeContaTests do Django). */
class PerfilTest extends TesteApi {

    private static final String PERFIL = "/api/v1/auth/profile/";
    private static final String SENHA_URL = "/api/v1/auth/change-password/";

    @Test
    void rn04PerfilSemTokenRetorna401() throws Exception {
        mvc.perform(get(PERFIL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").value("As credenciais de autenticação não foram fornecidas."));
    }

    @Test
    void verOPerfilTrazTodosOsCampos() throws Exception {
        Usuario joao = criarUsuario("joao", "joao@email.com", TipoUsuario.PROFISSIONAL, "João");
        getComo(PERFIL, joao)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(joao.getId().toString()))
                .andExpect(jsonPath("$.email").value("joao@email.com"))
                .andExpect(jsonPath("$.first_name").value("João"))
                .andExpect(jsonPath("$.tipo_usuario").value("profissional"))
                .andExpect(jsonPath("$.foto_perfil").doesNotExist())
                .andExpect(jsonPath("$.aceitando_pedidos").value(true))
                .andExpect(jsonPath("$.anos_experiencia").doesNotExist())
                .andExpect(jsonPath("$.quantidade_servicos").value(0))
                .andExpect(jsonPath("$.date_joined").isNotEmpty())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void editarPerfilAutenticado() throws Exception {
        Usuario joao = criarUsuario("joao", "joao@email.com");
        patchJson(PERFIL, mapa("telefone", "(85) 98888-7777"), joao)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.telefone").value("(85) 98888-7777"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void editarVariosCamposComTiposCertos() throws Exception {
        Usuario joao = criarUsuario("joao", "joao@email.com");
        patchJson(PERFIL, mapa("profissao", "Eletricista", "anos_experiencia", 7, "aceitando_pedidos", false,
                "data_nascimento", "1990-01-15", "bio", "Faço de tudo."), joao)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profissao").value("Eletricista"))
                .andExpect(jsonPath("$.anos_experiencia").value(7))
                .andExpect(jsonPath("$.aceitando_pedidos").value(false))
                .andExpect(jsonPath("$.data_nascimento").value("1990-01-15"));
    }

    @Test
    void camposInvalidosNoPerfilVoltamComMensagem() throws Exception {
        Usuario joao = criarUsuario("joao", "joao@email.com");
        patchJson(PERFIL, mapa("anos_experiencia", -1, "tipo_usuario", "chefe", "data_nascimento", "ontem"), joao)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.tipo_usuario[0]").value("\"chefe\" não é uma escolha válida."))
                .andExpect(jsonPath("$.detalhes.anos_experiencia[0]")
                        .value("Certifique-se de que este valor seja maior ou igual a 0."))
                .andExpect(jsonPath("$.detalhes.data_nascimento[0]").exists());
    }

    @Test
    void emailDoPerfilEhSomenteLeitura() throws Exception {
        Usuario joao = criarUsuario("joao", "joao@email.com");
        patchJson(PERFIL, mapa("email", "novo@email.com", "username", "outro"), joao)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("joao@email.com"))
                .andExpect(jsonPath("$.username").value("joao"));
        recarregar();
        assertThat(usuarios.findById(joao.getId()).orElseThrow().getEmail()).isEqualTo("joao@email.com");
    }

    @Test
    void alterarSenhaExigeSenhaAtual() throws Exception {
        Usuario joao = criarUsuario("joao", "joao@email.com");

        postJson(SENHA_URL, mapa("password_atual", "errada", "nova_password", "Nova-Senha-2026",
                "nova_password2", "Nova-Senha-2026"), joao)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.password_atual[0]").value("Senha atual incorreta."));

        postJson(SENHA_URL, mapa("password_atual", SENHA, "nova_password", "Nova-Senha-2026",
                "nova_password2", "Nova-Senha-2026"), joao)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value("Senha alterada com sucesso."));

        recarregar();
        Usuario atualizado = usuarios.findById(joao.getId()).orElseThrow();
        assertThat(encoder.matches("Nova-Senha-2026", atualizado.getPassword())).isTrue();
    }

    @Test
    void novaSenhaPrecisaConferirComAConfirmacao() throws Exception {
        Usuario joao = criarUsuario("joao", "joao@email.com");
        postJson(SENHA_URL, mapa("password_atual", SENHA, "nova_password", "Nova-Senha-2026",
                "nova_password2", "Outra-Senha-2026"), joao)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.nova_password2[0]").value("As senhas nao conferem."));
    }

    @Test
    void excluirContaApagaDadosPessoais() throws Exception {
        Usuario lia = criarUsuario("lia", "lia@email.com", TipoUsuario.PROFISSIONAL, "Lia");
        lia.setTelefone("85988887777");
        lia.setEndereco("Fortaleza, CE");
        usuarios.saveAndFlush(lia);

        deleteComo(PERFIL, lia).andExpect(status().isNoContent());

        recarregar();
        Usuario apagada = usuarios.findById(lia.getId()).orElseThrow();
        assertThat(apagada.isAtivo()).isFalse();
        assertThat(apagada.getTelefone()).isEmpty();
        assertThat(apagada.getEndereco()).isEmpty();
        assertThat(apagada.getEmail()).isNotEqualTo("lia@email.com").endsWith("@anonimo.invalid");
        assertThat(apagada.getFirstName()).isEqualTo("Usuario");
        assertThat(encoder.matches(SENHA, apagada.getPassword())).isFalse();

        // O e-mail volta a ficar livre e a conta antiga não entra mais.
        postJson("/api/v1/auth/login/", mapa("email", "lia@email.com", "password", SENHA))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenDaContaExcluidaDeixaDeFuncionar() throws Exception {
        Usuario lia = criarUsuario("lia", "lia@email.com");
        String access = jwt.novoAcesso(lia.getId());
        deleteComo(PERFIL, lia).andExpect(status().isNoContent());

        mvc.perform(get(PERFIL).header("Authorization", "Bearer " + access))
                .andExpect(status().isUnauthorized());
    }

    /** Gera uma imagem de verdade (o servidor decodifica a foto, como o Pillow faz no Django). */
    private static byte[] imagem(String formato) throws Exception {
        BufferedImage img = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        ImageIO.write(img, formato, saida);
        return saida.toByteArray();
    }

    private ResultActions enviarFoto(Usuario usuario, String nome, String tipo, byte[] conteudo) throws Exception {
        MockMultipartFile foto = new MockMultipartFile("foto_perfil", nome, tipo, conteudo);
        return mvc.perform(multipart(HttpMethod.PATCH, PERFIL).file(foto).with(como(usuario)));
    }

    @Test
    void enviarFotoDePerfil() throws Exception {
        Usuario joao = criarUsuario("joao", "joao@email.com");
        byte[] png = imagem("png");

        String resposta = enviarFoto(joao, "minha.png", "image/png", png)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.foto_perfil").value(org.hamcrest.Matchers.matchesRegex(
                        "http://localhost/media/perfis/[0-9a-f]{32}\\.png")))
                .andReturn().getResponse().getContentAsString();

        // A foto fica disponível publicamente em /media/.
        String url = json.readTree(resposta).get("foto_perfil").asString();
        mvc.perform(get(url.replace("http://localhost", ""))).andExpect(status().isOk())
                .andExpect(content().bytes(png));
    }

    @Test
    void aceitaJpegGifEWebp() throws Exception {
        Usuario joao = criarUsuario("joao", "joao@email.com");
        enviarFoto(joao, "a.jpg", "image/jpeg", imagem("jpg")).andExpect(status().isOk())
                .andExpect(jsonPath("$.foto_perfil").value(org.hamcrest.Matchers.endsWith(".jpg")));
        enviarFoto(joao, "a.gif", "image/gif", imagem("gif")).andExpect(status().isOk())
                .andExpect(jsonPath("$.foto_perfil").value(org.hamcrest.Matchers.endsWith(".gif")));

        // WebP: o Java não decodifica, então só o cabeçalho RIFF/WEBP é conferido.
        byte[] webp = {'R', 'I', 'F', 'F', 12, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' ', 0, 0, 0, 0};
        enviarFoto(joao, "a.webp", "image/webp", webp).andExpect(status().isOk())
                .andExpect(jsonPath("$.foto_perfil").value(org.hamcrest.Matchers.endsWith(".webp")));
    }

    @Test
    void trocarAFotoApagaAAntiga() throws Exception {
        Usuario joao = criarUsuario("joao", "joao@email.com");
        String primeira = campo(enviarFoto(joao, "a.png", "image/png", imagem("png")), "foto_perfil");
        enviarFoto(joao, "b.png", "image/png", imagem("png")).andExpect(status().isOk());
        mvc.perform(get(primeira.replace("http://localhost", ""))).andExpect(status().isNotFound());
    }

    @Test
    void arquivoQueNaoEImagemEhRejeitado() throws Exception {
        Usuario joao = criarUsuario("joao", "joao@email.com");
        enviarFoto(joao, "virus.png", "image/png", "isto nao e uma imagem".getBytes())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.foto_perfil[0]").value(UsuarioService.MENSAGEM_IMAGEM_INVALIDA));
    }

    @Test
    void imagemCorrompidaOuTruncadaEhRejeitada() throws Exception {
        Usuario joao = criarUsuario("joao", "joao@email.com");
        // Começa como PNG mas não é uma imagem inteira: o Django (Pillow) também recusa.
        byte[] truncada = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
        enviarFoto(joao, "a.png", "image/png", truncada)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.foto_perfil[0]").value(UsuarioService.MENSAGEM_IMAGEM_INVALIDA));
    }

    @Test
    void fotoMuitoGrandeEhRejeitada() throws Exception {
        Usuario joao = criarUsuario("joao", "joao@email.com");
        byte[] grande = new byte[5 * 1024 * 1024 + 1];
        enviarFoto(joao, "enorme.png", "image/png", grande)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.foto_perfil[0]").value("A imagem é muito grande. O tamanho máximo é 5 MB."));
    }
}
