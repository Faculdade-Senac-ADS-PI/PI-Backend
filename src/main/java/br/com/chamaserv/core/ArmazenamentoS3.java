package br.com.chamaserv.core;

import java.net.URI;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * Guarda as fotos num bucket S3 (em produção, o Supabase Storage pelo endpoint compatível com S3).
 * O disco do container é apagado a cada deploy, então produção precisa disto.
 */
public class ArmazenamentoS3 implements ArmazenamentoFotos {

    private final S3Client cliente;
    private final String bucket;
    private final String urlBase;

    public ArmazenamentoS3(ChamaservProperties.Fotos props) {
        this.bucket = props.bucket();
        this.cliente = S3Client.builder()
                .httpClientBuilder(UrlConnectionHttpClient.builder())
                .endpointOverride(URI.create(props.endpointUrl()))
                .region(Region.of(props.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(props.accessKey(), props.secretKey())))
                // O Supabase exige o bucket no caminho da URL (não no nome do host).
                .forcePathStyle(true)
                // Serviços compatíveis com S3 costumam não aceitar os checksums novos do SDK.
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .build();
        this.urlBase = montarUrlBase(props);
    }

    /** Endereço público dos arquivos: o domínio configurado ou, na falta dele, endpoint/bucket. */
    static String montarUrlBase(ChamaservProperties.Fotos props) {
        String dominio = props.dominioPublico();
        if (dominio != null && !dominio.isBlank()) {
            String limpo = dominio.strip().replaceAll("/+$", "");
            return limpo.startsWith("http") ? limpo : "https://" + limpo;
        }
        return props.endpointUrl().strip().replaceAll("/+$", "") + "/" + props.bucket();
    }

    @Override
    public void salvar(String chave, byte[] conteudo, String tipoMime) {
        cliente.putObject(
                PutObjectRequest.builder().bucket(bucket).key(chave).contentType(tipoMime).build(),
                RequestBody.fromBytes(conteudo));
    }

    @Override
    public void apagar(String chave) {
        try {
            cliente.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(chave).build());
        } catch (RuntimeException e) {
            // apagar a foto antiga é só limpeza: não deve derrubar a requisição
        }
    }

    @Override
    public String url(String chave) {
        return urlBase + "/" + chave;
    }
}
