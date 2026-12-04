package br.com.chamaserv.core;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Escolhe onde guardar as fotos e, no modo local, serve os arquivos em /media/. */
@Configuration
public class MidiaConfig implements WebMvcConfigurer {

    private final ChamaservProperties props;

    public MidiaConfig(ChamaservProperties props) {
        this.props = props;
    }

    @Bean
    ArmazenamentoFotos armazenamentoFotos() {
        // O armazenamento S3 (Supabase) entra no Dia 4; até lá tudo fica em disco.
        return new ArmazenamentoLocal(props.fotos().pastaLocal());
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        if (!props.fotos().usaS3()) {
            String pasta = new ArmazenamentoLocal(props.fotos().pastaLocal()).pasta().toUri().toString();
            registry.addResourceHandler("/media/**").addResourceLocations(pasta);
        }
    }
}
