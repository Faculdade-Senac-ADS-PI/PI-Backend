package br.com.chamaserv;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Base dos testes de API: sobe a aplicação inteira com Postgres real (Testcontainers)
 * e chama os endpoints com MockMvc. Cada teste roda numa transação que é desfeita no
 * fim, então os cenários não interferem uns nos outros (as categorias padrão, criadas
 * pela migração V2, continuam lá).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
public abstract class TesteApi {

    @Autowired
    protected MockMvc mvc;
}
