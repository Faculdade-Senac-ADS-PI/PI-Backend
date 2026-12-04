package br.com.chamaserv.core;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Guarda as fotos numa pasta do disco e as serve em /media/ (somente desenvolvimento e testes). */
public class ArmazenamentoLocal implements ArmazenamentoFotos {

    private final Path pasta;

    public ArmazenamentoLocal(String pasta) {
        this.pasta = Path.of(pasta).toAbsolutePath().normalize();
    }

    public Path pasta() {
        return pasta;
    }

    @Override
    public void salvar(String chave, byte[] conteudo, String tipoMime) {
        try {
            Path destino = resolver(chave);
            Files.createDirectories(destino.getParent());
            Files.write(destino, conteudo);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível gravar a foto", e);
        }
    }

    @Override
    public void apagar(String chave) {
        try {
            Files.deleteIfExists(resolver(chave));
        } catch (IOException e) {
            // apagar a foto antiga é só limpeza: não deve derrubar a requisição
        }
    }

    @Override
    public String url(String chave) {
        return ServletUriComponentsBuilder.fromCurrentContextPath().path("/media/").path(chave).toUriString();
    }

    /** Garante que a chave não escapa da pasta de fotos. */
    private Path resolver(String chave) {
        Path destino = pasta.resolve(chave).normalize();
        if (!destino.startsWith(pasta)) {
            throw new IllegalArgumentException("Chave inválida: " + chave);
        }
        return destino;
    }
}
