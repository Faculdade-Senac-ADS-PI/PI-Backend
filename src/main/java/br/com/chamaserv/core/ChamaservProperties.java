package br.com.chamaserv.core;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configurações próprias do ChamaServ (prefixo "chamaserv" no application.yml).
 * Equivalem às variáveis lidas com python-decouple no settings do Django.
 */
@ConfigurationProperties("chamaserv")
public record ChamaservProperties(
        String secretKey,
        String corsAllowedOrigins,
        boolean corsLiberarTudo,
        boolean apiDocsPublicas,
        Limites limites,
        Fotos fotos) {

    /** Limites de requisição no formato "5/min" ou "600/hour". */
    public record Limites(
            String anon,
            String user,
            String login,
            String registro,
            String token,
            String contratacao,
            int numProxies) {
    }

    public record Fotos(
            String pastaLocal,
            String bucket,
            String endpointUrl,
            String region,
            String accessKey,
            String secretKey,
            String dominioPublico) {

        /** Com bucket configurado as fotos vão para o S3 (Supabase Storage); senão, para o disco. */
        public boolean usaS3() {
            return bucket != null && !bucket.isBlank();
        }
    }
}
