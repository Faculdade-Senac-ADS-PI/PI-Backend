package br.com.chamaserv.core;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;

/** Documentação da API (Swagger). O botão "Authorize" aceita o token JWT do login. */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI chamaservOpenApi(ObjectProvider<BuildProperties> build) {
        // A versão vem do pom.xml (única fonte da verdade); fora do Maven (ex.: algumas IDEs) cai em "dev".
        String versao = build.getIfAvailable() == null ? "dev" : build.getObject().getVersion();
        return new OpenAPI()
                .info(new Info()
                        .title("ChamaServ API")
                        .version(versao)
                        .description("API REST para plataforma de divulgação e venda de serviços. "
                                + "Permite que profissionais e empresas publiquem seus serviços "
                                + "e que clientes encontrem e contratem profissionais."))
                .components(new Components().addSecuritySchemes("BearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("BearerAuth"))
                .addTagsItem(new Tag().name("auth").description("Cadastro, login e tokens"))
                .addTagsItem(new Tag().name("usuarios").description("Perfil do usuário logado"))
                .addTagsItem(new Tag().name("servicos").description("Serviços publicados"))
                .addTagsItem(new Tag().name("categorias").description("Categorias de serviços"))
                .addTagsItem(new Tag().name("profissionais").description("Catálogo público e estatísticas"))
                .addTagsItem(new Tag().name("contratacoes").description("Pedidos de contratação e avaliações"));
    }
}
