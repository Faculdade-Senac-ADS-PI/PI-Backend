package br.com.chamaserv.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Armazenamento das fotos: pasta local e montagem do endereço público do S3 (Supabase). */
class ArmazenamentoTest {

    private static ChamaservProperties.Fotos fotos(String endpoint, String dominio) {
        return new ChamaservProperties.Fotos("fotos", "fotos-perfil", endpoint, "us-east-1", "ak", "sk", dominio);
    }

    @Test
    void enderecoPublicoUsaODominioConfiguradoSemBarraNoFim() {
        var props = fotos("https://abc.supabase.co/storage/v1/s3",
                "abc.supabase.co/storage/v1/object/public/fotos-perfil/");
        assertThat(ArmazenamentoS3.montarUrlBase(props))
                .isEqualTo("https://abc.supabase.co/storage/v1/object/public/fotos-perfil");
    }

    @Test
    void enderecoPublicoAceitaDominioJaComHttps() {
        var props = fotos("https://abc.supabase.co/storage/v1/s3", "https://cdn.exemplo.com/fotos");
        assertThat(ArmazenamentoS3.montarUrlBase(props)).isEqualTo("https://cdn.exemplo.com/fotos");
    }

    @Test
    void semDominioUsaEndpointMaisBucket() {
        var props = fotos("https://abc.supabase.co/storage/v1/s3/", "");
        assertThat(ArmazenamentoS3.montarUrlBase(props)).isEqualTo("https://abc.supabase.co/storage/v1/s3/fotos-perfil");
    }

    @Test
    void s3SoEUsadoComBucketConfigurado() {
        assertThat(fotos("x", "y").usaS3()).isTrue();
        assertThat(new ChamaservProperties.Fotos("fotos", "", "", "us-east-1", "", "", "").usaS3()).isFalse();
    }

    @Test
    void armazenamentoLocalGravaEApagaArquivos(@TempDir Path pasta) throws Exception {
        ArmazenamentoLocal local = new ArmazenamentoLocal(pasta.toString());
        local.salvar("perfis/a.png", new byte[] {1, 2, 3}, "image/png");
        assertThat(Files.readAllBytes(pasta.resolve("perfis/a.png"))).containsExactly(1, 2, 3);
        local.apagar("perfis/a.png");
        assertThat(pasta.resolve("perfis/a.png")).doesNotExist();
        local.apagar("perfis/nao-existe.png"); // não dá erro
    }

    @Test
    void armazenamentoLocalNaoSaiDaPasta(@TempDir Path pasta) {
        ArmazenamentoLocal local = new ArmazenamentoLocal(pasta.toString());
        assertThatThrownBy(() -> local.salvar("../fora.txt", new byte[] {1}, "text/plain"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
