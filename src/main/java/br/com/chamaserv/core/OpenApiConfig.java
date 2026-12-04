package br.com.chamaserv.core;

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
    OpenAPI chamaservOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("ChamaServ API")
                        .version("1.0.0")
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
