package br.com.chamaserv.core;

/**
 * Onde as fotos de perfil ficam guardadas: em disco no desenvolvimento e
 * no Supabase Storage (protocolo S3) em produção.
 */
public interface ArmazenamentoFotos {

    /** Grava o arquivo com a chave informada (ex.: "perfis/abc123.jpg"). */
    void salvar(String chave, byte[] conteudo, String tipoMime);

    /** Remove o arquivo, se existir. Não falha quando ele já não existe. */
    void apagar(String chave);

    /** URL pública absoluta da foto. */
    String url(String chave);
}
