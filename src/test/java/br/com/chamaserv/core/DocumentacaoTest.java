package br.com.chamaserv.core;

import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import br.com.chamaserv.TesteApi;

/** Swagger e esquema OpenAPI, abertos por padrão (em produção ficam fechados). */
class DocumentacaoTest extends TesteApi {

    @Test
    void esquemaOpenApiListaAsRotasDaApi() throws Exception {
        mvc.perform(get("/api/schema/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("ChamaServ API"))
                .andExpect(jsonPath("$.info.version").value(org.hamcrest.Matchers.matchesRegex("\\d+\\.\\d+\\.\\d+.*")))
                .andExpect(jsonPath("$.paths['/api/v1/servicos/']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/profissionais/']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/contratacoes/{id}/avaliar/']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/login/']").exists())
                .andExpect(jsonPath("$.components.securitySchemes.BearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.tags[*].name",
                        hasItems("auth", "usuarios", "servicos", "categorias", "profissionais", "contratacoes")));
    }

    @Test
    void swaggerUiEstaDisponivel() throws Exception {
        mvc.perform(get("/api/docs/")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/api/docs/swagger-ui/index.html")).andExpect(status().isOk());
    }
}
